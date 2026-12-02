package com.notaingreso;

import java.io.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Todas las operaciones usan parámetros SQL y nombres de columnas de metadatos verificados. */
public final class Repo {
    private final DbConfig cfg;
    public Repo(DbConfig c){cfg=c;}
    public Connection connect() throws SQLException {return cfg.connect();}
    public record Data(List<String> columns,List<LinkedHashMap<String,Object>> rows,long total){ }
    public record Page(Data data,int limit,int offset){ }
    public static Data result(ResultSet rs) throws SQLException {
        List<String> cols=new ArrayList<>();ResultSetMetaData m=rs.getMetaData();
        for(int i=1;i<=m.getColumnCount();i++)cols.add(m.getColumnLabel(i));
        List<LinkedHashMap<String,Object>> rows=new ArrayList<>();
        while(rs.next()){LinkedHashMap<String,Object> r=new LinkedHashMap<>();for(int i=1;i<=cols.size();i++)r.put(cols.get(i-1),rs.getObject(i));rows.add(r);}
        return new Data(cols,rows,rows.size());
    }
    public Data query(String sql,List<?> params) throws SQLException {
        try(Connection c=connect();PreparedStatement p=c.prepareStatement(sql)){
            bind(p,params);try(ResultSet r=p.executeQuery()){return result(r);}
        }
    }
    public Schema inspect() throws SQLException {try(Connection c=connect()){return new Schema(c);}}
    public String identity() throws SQLException {
        try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT current_database(),current_user,version()")){
            r.next();return r.getString(1)+" / "+r.getString(2)+" / "+r.getString(3).split(",")[0];
        }
    }
    private static void bind(PreparedStatement p,List<?> values) throws SQLException {
        int i=1;for(Object value:values){if(value==null)p.setNull(i++,Types.NULL);else p.setObject(i++,value);}
    }
    public long count(Schema.Table t) throws SQLException {try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT COUNT(*) FROM public."+Schema.q(t.name))){r.next();return r.getLong(1);}}
    public Map<String,Long> summary(Schema schema) throws SQLException {
        Map<String,Long> out=new LinkedHashMap<>();try(Connection c=connect();Statement st=c.createStatement()){
            for(Schema.Table t:schema.all())if(!t.cols.isEmpty())try(ResultSet r=st.executeQuery("SELECT COUNT(*) FROM public."+Schema.q(t.name))){r.next();out.put(t.name,r.getLong(1));}
        }return out;
    }
    public Page page(Schema.Table t,int limit,int offset,String search) throws SQLException {
        limit=Math.max(1,Math.min(200,limit));offset=Math.max(0,offset);
        StringBuilder filter=new StringBuilder();List<Object> args=new ArrayList<>();
        if(search!=null && !search.isBlank()){
            filter.append(" WHERE (");for(int i=0;i<t.cols.size();i++){
                if(i>0)filter.append(" OR ");filter.append("CAST(").append(Schema.q(t.cols.get(i).name())).append(" AS TEXT) ILIKE ? ESCAPE '!'");
                args.add("%"+search.strip().replace("!","!!").replace("%","!%").replace("_","!_")+"%");
            }filter.append(')');
        }
        String target="public."+Schema.q(t.name);
        StringBuilder order=new StringBuilder();if(!t.pk.isEmpty()){
            order.append(" ORDER BY ");for(int i=0;i<t.pk.size();i++){if(i>0)order.append(',');order.append(Schema.q(t.pk.get(i))).append(" DESC NULLS LAST");}
        }
        try(Connection c=connect()){
            long total;try(PreparedStatement st=c.prepareStatement("SELECT COUNT(*) FROM "+target+filter)){bind(st,args);try(ResultSet r=st.executeQuery()){r.next();total=r.getLong(1);}}
            try(PreparedStatement st=c.prepareStatement("SELECT * FROM "+target+filter+order+" LIMIT ? OFFSET ?")){
                List<Object> values=new ArrayList<>(args);values.add(limit);values.add(offset);bind(st,values);
                try(ResultSet r=st.executeQuery()){Data data=result(r);return new Page(new Data(data.columns,data.rows,total),limit,offset);}
            }
        }
    }
    /** Devuelve nuevo contenido sólo si se completó la transacción. */
    public void create(Schema.Table t,Map<String,String> values) throws SQLException {
        List<String> cols=new ArrayList<>();List<Object> args=new ArrayList<>();
        for(Schema.Col col:t.cols){if(col.generated())continue;
            String raw=values.get(col.name());if(col.auto() && (raw==null||raw.isBlank()))continue;
            if(raw==null){if(col.required())throw new SQLException("Campo obligatorio: "+col.name());continue;}
            cols.add(col.name());args.add(convert(col,raw));
        }
        String sql;
        if(cols.isEmpty())sql="INSERT INTO public."+Schema.q(t.name)+" DEFAULT VALUES";
        else sql="INSERT INTO public."+Schema.q(t.name)+" ("+String.join(",",cols.stream().map(Schema::q).toList())+") VALUES ("+String.join(",",Collections.nCopies(cols.size(),"?"))+")";
        try(Connection c=connect()){c.setAutoCommit(false);try(PreparedStatement st=c.prepareStatement(sql)){bind(st,args);st.executeUpdate();c.commit();}catch(SQLException e){c.rollback();throw e;}}
    }
    public void update(Schema.Table t,Map<String,Object> original,Map<String,String> values) throws SQLException {
        if(!t.editable())throw new SQLException("La tabla no tiene clave primaria.");
        List<String> cols=new ArrayList<>();List<Object> args=new ArrayList<>();
        for(Schema.Col col:t.cols){if(col.generated()||t.pk.contains(col.name())||!values.containsKey(col.name()))continue;cols.add(col.name());args.add(convert(col,values.get(col.name())));}
        if(cols.isEmpty())throw new SQLException("No hay campos editables.");
        String changes=String.join(",",cols.stream().map(c->Schema.q(c)+"=?").toList());
        String where=String.join(" AND ",t.pk.stream().map(p->Schema.q(p)+"=?").toList());
        for(String key:t.pk)args.add(original.get(key));
        try(Connection c=connect()){c.setAutoCommit(false);try(PreparedStatement st=c.prepareStatement("UPDATE public."+Schema.q(t.name)+" SET "+changes+" WHERE "+where)){
            bind(st,args);if(st.executeUpdate()!=1)throw new SQLException("El registro ya no existe o la clave cambió.");c.commit();
        }catch(SQLException e){c.rollback();throw e;}}
    }
    public void delete(Schema.Table t,Map<String,Object> original) throws SQLException {
        if(!t.editable())throw new SQLException("La tabla no tiene clave primaria.");
        String where=String.join(" AND ",t.pk.stream().map(p->Schema.q(p)+"=?").toList());
        try(Connection c=connect()){c.setAutoCommit(false);try(PreparedStatement st=c.prepareStatement("DELETE FROM public."+Schema.q(t.name)+" WHERE "+where)){
            bind(st,t.pk.stream().map(original::get).toList());if(st.executeUpdate()!=1)throw new SQLException("No se encontró el registro seleccionado.");c.commit();
        }catch(SQLException e){c.rollback();throw e;}}
    }
    private static Object convert(Schema.Col col,String raw) throws SQLException {
        if(raw==null || raw.isBlank()) {
            if(col.required())throw new SQLException("El campo «"+col.name()+"» es obligatorio.");
            return (col.base().equals("varchar") || col.base().equals("bpchar") || col.base().equals("text"))?"":null;
        }
        String base=col.base();
        try {
            if(base.equals("date"))return java.sql.Date.valueOf(raw.trim());
            if(base.equals("timestamp")||base.equals("timestamptz"))return java.sql.Timestamp.valueOf(raw.trim().replace('T',' '));
            if(base.equals("int2")||base.equals("int4"))return Integer.valueOf(raw.trim());
            if(base.equals("int8"))return Long.valueOf(raw.trim());
            if(Set.of("numeric","float4","float8","money").contains(base))return new BigDecimal(raw.trim());
            if(base.equals("bool"))return Boolean.parseBoolean(raw.trim());
        }catch(RuntimeException ex){throw new SQLException("Formato inválido en «"+col.name()+"»: "+raw);}
        return raw;
    }
    public Map<String,String> choices(String table,String key,String label) throws SQLException {
        Map<String,String> options=new LinkedHashMap<>();
        String sql="SELECT "+Schema.q(key)+"::text, "+Schema.q(label)+"::text FROM public."+Schema.q(table)+" ORDER BY "+Schema.q(key)+" LIMIT 500";
        try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)){
            while(r.next())options.put(r.getString(1),r.getString(1)+" · "+(r.getString(2)==null?"":r.getString(2)));
        }return options;
    }
    public static String csv(List<String> columns,List<LinkedHashMap<String,Object>> rows){
        StringBuilder b=new StringBuilder("\uFEFF");b.append(String.join(",",columns.stream().map(Repo::csvField).toList())).append("\r\n");
        for(Map<String,Object> row:rows){List<String> fields=new ArrayList<>();for(String k:columns)fields.add(csvField(row.get(k)==null?"":row.get(k).toString()));b.append(String.join(",",fields)).append("\r\n");}
        return b.toString();
    }
    static String csvField(String s){
        // Protege al abrir con Excel contra ejecución de fórmulas.
        String cleaned=s.replace("\0","");
        if(!cleaned.isBlank() && "=+-@".indexOf(cleaned.stripLeading().charAt(0))>=0)cleaned="'"+cleaned;
        return "\""+cleaned.replace("\"","\"\"")+"\"";
    }
    public static void writeCsv(Path path,Data data) throws IOException{Files.writeString(path,csv(data.columns,data.rows),StandardCharsets.UTF_8);}
    public boolean auditInstalled() throws SQLException {
        try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT to_regclass('gdi_app.auditoria') IS NOT NULL")){r.next();return r.getBoolean(1);}
    }
    public boolean reviewInstalled() throws SQLException{
        try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT to_regprocedure('gdi_app.registrar_revision(text)') IS NOT NULL")){r.next();return r.getBoolean(1);}
    }
    public void review(String description) throws SQLException {
        if(description==null||description.isBlank()||description.length()>250)throw new SQLException("Descripción requerida (1 a 250 caracteres).");
        try(Connection c=connect();PreparedStatement p=c.prepareStatement("CALL gdi_app.registrar_revision(?)")){p.setString(1,description.trim());p.execute();}
    }
    public Data auditLog() throws SQLException{return query("SELECT id,tabla,operacion,fecha,usuario_bd FROM gdi_app.auditoria ORDER BY fecha DESC,id DESC LIMIT 100",List.of());}
    public Data reviewLog() throws SQLException{return query("SELECT id,modulo,detalle,fecha FROM gdi_app.registro_procedimientos ORDER BY id DESC LIMIT 50",List.of());}
}
