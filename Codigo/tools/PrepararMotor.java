import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Ejecutado únicamente en el equipo que construye el instalador, con JDK 21. */
public class PrepararMotor {
    static final String ZIP="postgresql-18.7-1-windows-x64-binaries.zip";
    static final String EDB="https://get.enterprisedb.com/postgresql/"+ZIP;
    static final String VC="https://aka.ms/vc14/vc_redist.x64.exe";
    static final HttpClient HTTP=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(40)).build();
    static void download(String url,Path dest)throws Exception{
        Path partial=dest.resolveSibling(dest.getFileName()+".part");
        Files.deleteIfExists(partial);System.out.println("Descargando: "+url);
        try{
            var response=HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(40)).GET().build(),HttpResponse.BodyHandlers.ofFile(partial));
            if(response.statusCode()!=200||Files.size(partial)==0)throw new IOException("HTTP "+response.statusCode()+" para "+url);
            Files.move(partial,dest,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(partial);}
    }
    static String hash(Path p)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=Files.newInputStream(p)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}return HexFormat.of().formatHex(md.digest());
    }
    static void checkSignature(Path vc)throws Exception{
        // Verificar el redistribuible de Microsoft, no ejecutar ninguna descarga en esta etapa.
        String command="$ErrorActionPreference='Stop'; $s=Get-AuthenticodeSignature -LiteralPath $env:NOTA_VC_PATH; if($s.Status -ne 'Valid' -or $s.SignerCertificate.Subject -notmatch 'Microsoft Corporation'){exit 1}; Write-Output 'Firma Microsoft válida'";
        ProcessBuilder pb=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-Command",command).inheritIO();pb.environment().put("NOTA_VC_PATH",vc.toAbsolutePath().toString());
        if(pb.start().waitFor()!=0)throw new IOException("No se pudo verificar la firma Authenticode del redistribuible Microsoft.");
    }
    static void extract(Path zip,Path dest)throws Exception{
        // Solo motor y documentación/licencias, sin pgAdmin ni herramientas gráficas ajenas.
        Files.createDirectories(dest);
        try(ZipInputStream in=new ZipInputStream(Files.newInputStream(zip))){ZipEntry e;
            while((e=in.getNextEntry())!=null){String name=e.getName().replace('\\','/');
                if(!name.startsWith("pgsql/"))continue;
                String rel=name.substring(6);if(rel.isBlank())continue;
                String first=rel.split("/",2)[0].toLowerCase(Locale.ROOT);
                boolean topFile=!rel.contains("/")&&!e.isDirectory();
                boolean include=Set.of("bin","lib","share","doc","licenses","license").contains(first)||topFile;
                if(!include)continue;
                Path out=dest.resolve(rel).normalize();if(!out.startsWith(dest.normalize()))throw new IOException("Ruta insegura en ZIP");
                if(e.isDirectory())Files.createDirectories(out);else{Files.createDirectories(out.getParent());Files.copy(in,out,StandardCopyOption.REPLACE_EXISTING);}
            }
        }
        for(String file:List.of("bin/postgres.exe","bin/pg_ctl.exe","bin/initdb.exe","bin/psql.exe","bin/pg_restore.exe","bin/libpq.dll","share/postgresql.conf.sample","share/pg_hba.conf.sample"))
            if(!Files.isRegularFile(dest.resolve(file)))throw new IOException("No se encontró "+file+" en los binarios oficiales.");
    }
    public static void main(String[] args)throws Exception{
        if(!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")||!System.getProperty("os.arch").equalsIgnoreCase("amd64"))throw new IOException("Construir en Windows x64 con JDK 21 x64.");
        Path cache=Path.of("build","dependencias-postgresql").toAbsolutePath();Files.createDirectories(cache);
        Path zip=cache.resolve(ZIP),sum=cache.resolve(ZIP+".sha256"),vc=cache.resolve("vc_redist.x64.exe");
        if(!Files.exists(sum))download(EDB+".sha256",sum);
        Matcher m=Pattern.compile("(?i)\\b[0-9a-f]{64}\\b").matcher(Files.readString(sum));if(!m.find())throw new IOException("Formato de checksum oficial no reconocido.");String expected=m.group().toLowerCase(Locale.ROOT);
        if(!Files.exists(zip)||!hash(zip).equals(expected))download(EDB,zip);
        if(!hash(zip).equals(expected))throw new IOException("SHA256 de PostgreSQL no coincide. No se utilizará el archivo.");
        if(!Files.exists(vc))download(VC,vc);checkSignature(vc);
        Path dest=Path.of("dist","NotaIngresoAlmacen","postgresql").toAbsolutePath();extract(zip,dest);
        Path scripts=Path.of("dist","NotaIngresoAlmacen","instalacion_bd");Files.createDirectories(scripts);
        try(var files=Files.list(Path.of("instalacion_bd"))){for(Path f:files.filter(x->x.toString().endsWith(".sql")).toList())Files.copy(f,scripts.resolve(f.getFileName()),StandardCopyOption.REPLACE_EXISTING);}
        System.out.println("[OK] Motor PostgreSQL verificado y empaquetado. SHA256: "+expected);
    }
}
