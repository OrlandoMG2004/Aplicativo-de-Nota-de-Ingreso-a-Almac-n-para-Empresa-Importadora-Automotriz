package com.notaingreso;

import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** PostgreSQL privado para la distribución Windows. No usa ni modifica servicios existentes. */
public final class LocalDatabase implements AutoCloseable {
    static final String DB="bd_nota_ingreso", USER="nota_app", ADMIN="nota_admin";
    private final Path home, bin, scripts, data, log, portFile;
    private final FileChannel channel;
    private final FileLock lock;
    private int port;
    private boolean closed;
    private String adminSecret, appSecret;
    private LocalDatabase(Path root) throws Exception {
        bin=root.resolve("postgresql/bin");scripts=root.resolve("instalacion_bd");
        String local=System.getenv("LOCALAPPDATA");
        if(local==null||local.isBlank())throw new IOException("LOCALAPPDATA no está disponible.");
        home=Path.of(local,"NotaIngresoAlmacen","postgres-local-v1");
        Files.createDirectories(home);
        data=home.resolve("data"); log=home.resolve("preparacion.log");portFile=home.resolve("puerto.txt");
        channel=FileChannel.open(home.resolve("uso.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        FileLock acquired;
        try{acquired=channel.tryLock();}catch(Exception e){channel.close();throw e;}
        if(acquired==null){channel.close();throw new IOException("El aplicativo local ya está abierto. Ciérralo antes de continuar.");}
        lock=acquired;
    }
    static Path root() {
        try {return Path.of(LocalDatabase.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent().getParent();}
        catch(Exception e){return Path.of(".").toAbsolutePath();}
    }
    public static boolean available(){return Files.isRegularFile(root().resolve("postgresql/bin/pg_ctl.exe"));}
    public static LocalDatabase start() throws Exception {
        LocalDatabase db=new LocalDatabase(root());
        try{db.prepare();return db;}catch(Exception e){db.close();throw new IOException("No se pudo preparar la base local. "+e.getMessage()+"\nRegistro: "+db.log,e);}
    }
    public static void stopExisting() throws Exception {
        try(LocalDatabase db=new LocalDatabase(root())){ if(db.running())db.require("pg_ctl",null,"-D",db.data.toString(),"-m","fast","-w","-t","60","stop"); }
    }
    private static String secret(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    private void note(String s)throws IOException{Files.writeString(log,java.time.Instant.now()+" "+s+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
    private static void atomic(Path p,String content)throws IOException{
        Path tmp=Files.createTempFile(p.getParent(),"tmp-",".txt");
        try{Files.writeString(tmp,content,StandardCharsets.UTF_8);try{Files.move(tmp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}
    }
    // DPAPI de Windows mediante SecureString. Nunca se pone una contraseña en la línea de comandos.
    private String dpapi(String input,boolean encrypt)throws Exception{
        String cmd=encrypt?"$ErrorActionPreference='Stop'; $s=[Console]::ReadLine(); ConvertFrom-SecureString (ConvertTo-SecureString $s -AsPlainText -Force)":"$ErrorActionPreference='Stop'; $s=[Console]::ReadLine(); $v=ConvertTo-SecureString $s; [Console]::WriteLine([System.Net.NetworkCredential]::new('', $v).Password)";
        String system=System.getenv("SystemRoot");
        Path ps=Path.of(system==null?"C:\\Windows":system,"System32","WindowsPowerShell","v1.0","powershell.exe");
        Process proc=new ProcessBuilder(ps.toString(),"-NoProfile","-NonInteractive","-Command",cmd).redirectError(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
        try(OutputStream out=proc.getOutputStream()){out.write((input+"\n").getBytes(StandardCharsets.US_ASCII));}
        if(!proc.waitFor(30,TimeUnit.SECONDS)){proc.destroyForcibly();throw new IOException("DPAPI no respondió.");}
        String result=new String(proc.getInputStream().readAllBytes(),StandardCharsets.US_ASCII).trim();
        if(proc.exitValue()!=0||result.isBlank())throw new IOException("No se pudo acceder a la protección de credenciales de Windows.");
        return result;
    }
    private String credential(String name)throws Exception{
        Path f=home.resolve(name+".dpapi");
        if(Files.isRegularFile(f))return dpapi(Files.readString(f).trim(),false);
        if(Files.exists(data.resolve("PG_VERSION")))throw new IOException("Falta una credencial protegida; no se reemplazará la base existente.");
        String s=secret();atomic(f,dpapi(s,true));return s;
    }
    private int tool(String exe,String password,String... args)throws Exception{
        ArrayList<String> cmd=new ArrayList<>();cmd.add(bin.resolve(exe+".exe").toString());cmd.addAll(Arrays.asList(args));
        ProcessBuilder pb=new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        pb.environment().keySet().removeIf(k->k.toUpperCase(Locale.ROOT).startsWith("PG"));
        if(password!=null)pb.environment().put("PGPASSWORD",password);
        pb.environment().put("PGCLIENTENCODING","UTF8");
        Process p=pb.start();p.getOutputStream().close();
        if(!p.waitFor(300,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException(exe+" superó el tiempo máximo.");}
        return p.exitValue();
    }
    private void require(String exe,String password,String... args)throws Exception{
        int rc=tool(exe,password,args);if(rc!=0)throw new IOException(exe+" terminó con código "+rc+". Revisa el registro.");
    }
    private boolean running()throws Exception{
        if(!Files.isRegularFile(data.resolve("PG_VERSION")))return false;
        int rc=tool("pg_ctl",null,"-D",data.toString(),"status");
        if(rc==0)return true;if(rc==3)return false;
        throw new IOException("No se pudo comprobar el estado del servidor privado: "+rc);
    }
    private static int freePort()throws IOException{
        try(ServerSocket s=new ServerSocket()){s.bind(new InetSocketAddress("127.0.0.1",55432));return 55432;}
        catch(IOException e){try(ServerSocket s=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){return s.getLocalPort();}}
    }
    private Connection connect(String db,String user,String pw)throws SQLException{
        Properties p=new Properties();p.setProperty("user",user);p.setProperty("password",pw);p.setProperty("connectTimeout","5");p.setProperty("sslmode","disable");
        return DriverManager.getConnection("jdbc:postgresql://127.0.0.1:"+port+"/"+db,p);
    }
    private static boolean exists(Connection c,String sql)throws SQLException{try(Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)){r.next();return r.getBoolean(1);}}
    private void prepare()throws Exception{
        note("Preparando PostgreSQL privado.");
        if(!Files.isRegularFile(scripts.resolve("estructura_final.sql")))throw new IOException("Faltan los scripts del instalador.");
        adminSecret=credential("administrador");appSecret=credential("aplicacion");
        if(!Files.exists(data.resolve("PG_VERSION"))){
            if(Files.exists(data)){try(var files=Files.list(data)){if(files.findAny().isPresent())throw new IOException("Existe una inicialización incompleta; se conservó para diagnóstico.");}}
            Path pw=Files.createTempFile(home,"init-",".tmp");
            try{Files.writeString(pw,adminSecret+"\n",StandardCharsets.US_ASCII);require("initdb",null,"-D",data.toString(),"--username="+ADMIN,"--pwfile="+pw,"--auth=scram-sha-256","--encoding=UTF8","--locale=C");}
            finally{Files.deleteIfExists(pw);}
        }
        if(running()){
            List<String> lines=Files.readAllLines(data.resolve("postmaster.pid"),StandardCharsets.UTF_8);
            port=Integer.parseInt(lines.get(3).trim());
        }else{
            port=freePort();atomic(portFile,Integer.toString(port));
            require("pg_ctl",null,"-D",data.toString(),"-l",home.resolve("servidor.log").toString(),"-o","-h 127.0.0.1 -p "+port,"-w","-t","90","start");
        }
        // La comprobación del directorio evita tocar otro PostgreSQL incluso si existe un conflicto de puerto.
        try(Connection c=connect("postgres",ADMIN,adminSecret); Statement s=c.createStatement()){
            try(ResultSet r=s.executeQuery("SHOW data_directory")){r.next();if(!Files.isSameFile(Path.of(r.getString(1)),data))throw new IOException("El servidor no pertenece a la instalación privada.");}
            if(!exists(c,"SELECT EXISTS(SELECT 1 FROM pg_roles WHERE rolname='nota_app')"))s.execute("CREATE ROLE nota_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD '"+appSecret+"'");
            if(!exists(c,"SELECT EXISTS(SELECT 1 FROM pg_database WHERE datname='bd_nota_ingreso')"))s.execute("CREATE DATABASE bd_nota_ingreso OWNER nota_app");
        }
        boolean installed;
        try(Connection c=connect(DB,USER,appSecret)){
            installed=exists(c,"SELECT to_regclass('gdi_app.instalacion_local') IS NOT NULL");
            if(!installed&&exists(c,"SELECT to_regclass('public.producto') IS NOT NULL OR to_regnamespace('gdi_app') IS NOT NULL"))throw new IOException("Se encontraron objetos previos sin marcador; no se sobrescribirán.");
        }
        if(!installed){
            require("psql",appSecret,"-X","-w","-h","127.0.0.1","-p",Integer.toString(port),"-U",USER,"-d",DB,"-v","ON_ERROR_STOP=1","--single-transaction","-f",scripts.resolve("estructura_final.sql").toString(),"-f",scripts.resolve("datos_demostracion.sql").toString(),"-f",scripts.resolve("verificar.sql").toString());
            note("Primera carga terminada y confirmada.");
        }
        try(Connection c=connect(DB,USER,appSecret);Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT count(*) FROM gdi_app.instalacion_local WHERE version=1")){r.next();if(r.getInt(1)!=1)throw new IOException("Versión de datos no reconocida.");}
        try(Connection c=connect(DB,USER,appSecret)){
            Schema schema=new Schema(c);if(schema.count()!=9)throw new IOException("Faltan tablas de negocio.");
            if(!installed || !Files.exists(home.resolve("reportes-ok.txt"))){
                var reports=Reports.define(schema);if(reports.size()!=10||reports.stream().filter(Reports.Report::join).count()!=6)throw new IOException("No se detectaron los diez reportes esperados.");
                for(var r:reports){if(!r.available())throw new IOException("Reporte no disponible: "+r.id());try(Statement st=c.createStatement();ResultSet rows=st.executeQuery(r.sql())){rows.getMetaData();}}
                note("Diez consultas ejecutadas, seis con JOIN.");atomic(home.resolve("reportes-ok.txt"),"1");
            }
        }
        note("Base privada lista en 127.0.0.1:"+port+".");
    }
    public void apply(DbConfig c){c.host="127.0.0.1";c.port=port;c.database=DB;c.user=USER;c.sslMode="disable";c.setPassword(appSecret.toCharArray());}
    @Override public synchronized void close(){
        if(closed)return;closed=true;
        try{if(running())require("pg_ctl",null,"-D",data.toString(),"-m","fast","-w","-t","60","stop");}catch(Exception e){try{note("No se pudo detener el clúster privado: "+e.getClass().getSimpleName());}catch(IOException ignored){}}
        adminSecret=null;appSecret=null;
        try{lock.release();}catch(Exception ignored){}try{channel.close();}catch(Exception ignored){}
    }
}
