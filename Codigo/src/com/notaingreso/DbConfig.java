package com.notaingreso;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;

/** Configuración local de PostgreSQL; jamás persiste la contraseña. */
public final class DbConfig {
    public String host = "127.0.0.1";
    public int port = 5432;
    public String database = "bd_nota_ingreso";
    public String user = "postgres";
    public String sslMode = "prefer";
    private char[] password = new char[0];
    public static Path path() { return Path.of(System.getProperty("user.home"), ".nota-ingreso-almacen", "conexion.properties"); }
    public static DbConfig load() {
        DbConfig c = new DbConfig();
        if (!Files.isRegularFile(path())) return c;
        try (InputStream in = Files.newInputStream(path())) {
            Properties p = new Properties(); p.load(in);
            c.host = p.getProperty("host", c.host); c.database = p.getProperty("database", c.database);
            c.user = p.getProperty("user", c.user); c.sslMode = p.getProperty("sslmode", c.sslMode);
            c.port = Integer.parseInt(p.getProperty("port", "5432"));
        } catch (Exception e) { System.err.println("Configuración local: " + e.getClass().getSimpleName()); }
        return c;
    }
    public void save() throws IOException {
        Files.createDirectories(path().getParent());
        Properties p = new Properties();
        p.setProperty("host", host); p.setProperty("port", Integer.toString(port));
        p.setProperty("database", database); p.setProperty("user", user); p.setProperty("sslmode", sslMode);
        try (OutputStream out = Files.newOutputStream(path())) { p.store(out, "Nota de Ingreso a Almacen - sin contrasena"); }
    }
    public void setPassword(char[] pass) {
        java.util.Arrays.fill(password,'\0');
        password = pass == null ? new char[0] : pass.clone();
    }
    public boolean hasPassword() { return password.length > 0; }
    public Connection connect() throws SQLException {
        if (!host.matches("[a-zA-Z0-9.:_-]{1,253}") || database.isBlank() || user.isBlank() || port < 1 || port > 65535)
            throw new SQLException("Datos de conexión inválidos; revisa servidor, puerto, base y usuario.");
        if (!java.util.Set.of("disable","allow","prefer","require","verify-ca","verify-full").contains(sslMode))
            throw new SQLException("Modo SSL inválido.");
        String url="jdbc:postgresql://"+(host.contains(":") && !host.startsWith("[")?"["+host+"]":host)+":"+port+"/"+database;
        Properties p=new Properties(); p.setProperty("user",user); p.setProperty("password",new String(password));
        p.setProperty("connectTimeout","5"); p.setProperty("loginTimeout","5");
        p.setProperty("stringtype","unspecified"); p.setProperty("ApplicationName","NotaIngresoAlmacen");
        p.setProperty("sslmode",sslMode);
        return DriverManager.getConnection(url,p);
    }
    public void clearSecret() { java.util.Arrays.fill(password,'\0'); password=new char[0]; }
}
