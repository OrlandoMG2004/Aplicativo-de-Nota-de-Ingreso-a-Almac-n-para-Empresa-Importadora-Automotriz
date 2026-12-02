package com.notaingreso;

import java.sql.*;
import java.util.*;

/** Metadatos obtenidos de las nueve tablas reales; no inventamos columnas. */
public final class Schema {
    public static final LinkedHashMap<String,String> TABLES = new LinkedHashMap<>();
    static {
        TABLES.put("producto","Productos"); TABLES.put("proveedor","Proveedores");
        TABLES.put("nota_ingreso","Notas de ingreso"); TABLES.put("detalle_nota","Detalle de notas");
        TABLES.put("factura","Facturas"); TABLES.put("guia_remision","Guías de remisión");
        TABLES.put("encargado","Encargados"); TABLES.put("transportista","Transportistas");
        TABLES.put("observacion_nota","Observaciones");
    }
    public record Col(String name,String type,String base,boolean notNull, boolean auto,boolean required, boolean generated) { }
    public record Rel(String source,String target,List<String[]> pairs,boolean inferred) { }
    public static final class Table {
        public final String name,label;
        public final List<Col> cols=new ArrayList<>();
        public final List<String> pk=new ArrayList<>();
        public final List<Rel> fks=new ArrayList<>();
        Table(String n) { name=n; label=TABLES.get(n); }
        public boolean editable() { return !pk.isEmpty() && !cols.isEmpty(); }
        public Col col(String name) { return cols.stream().filter(c->c.name.equals(name)).findFirst().orElseThrow(); }
    }
    private final LinkedHashMap<String,Table> tables=new LinkedHashMap<>();
    public Schema(Connection con) throws SQLException {
        for(String name:TABLES.keySet()) tables.put(name,new Table(name));
        try(PreparedStatement ps=con.prepareStatement("""
            SELECT c.relname, a.attname,pg_catalog.format_type(a.atttypid,a.atttypmod) AS data_type,
                   t.typname AS base_type,a.attnotnull,pg_get_expr(ad.adbin,ad.adrelid) AS default_expr,
                   a.attidentity,a.attgenerated
            FROM pg_catalog.pg_class c JOIN pg_catalog.pg_namespace n ON n.oid=c.relnamespace
            JOIN pg_catalog.pg_attribute a ON a.attrelid=c.oid
            JOIN pg_catalog.pg_type t ON t.oid=a.atttypid
            LEFT JOIN pg_catalog.pg_attrdef ad ON ad.adrelid=a.attrelid AND ad.adnum=a.attnum
            WHERE n.nspname='public' AND c.relkind IN ('r','p') AND a.attnum>0 AND NOT a.attisdropped
            ORDER BY c.relname,a.attnum""" );ResultSet rs=ps.executeQuery()) {
            while(rs.next()) {
                Table table=tables.get(rs.getString(1)); if(table==null)continue;
                String def=rs.getString("default_expr"),identity=rs.getString("attidentity"),generated=rs.getString("attgenerated");
                boolean hasId=identity!=null&&!identity.isEmpty(); boolean isGen=generated!=null&&!generated.isEmpty();
                boolean auto=hasId || isGen || (def!=null && def.contains("nextval("));
                boolean required=rs.getBoolean("attnotnull") && def==null && !hasId && !isGen;
                table.cols.add(new Col(rs.getString(2),rs.getString("data_type"),rs.getString("base_type"),rs.getBoolean("attnotnull"),auto,required,isGen));
            }
        }
        DatabaseMetaData m=con.getMetaData();
        for(Table t:tables.values()) {
            TreeMap<Short,String> ordered=new TreeMap<>();
            try(ResultSet rs=m.getPrimaryKeys(null,"public",t.name)){
                while(rs.next()) ordered.put(rs.getShort("KEY_SEQ"),rs.getString("COLUMN_NAME"));
            }
            t.pk.addAll(ordered.values());
            Map<String,TreeMap<Short,String[]>> group=new LinkedHashMap<>();
            try(ResultSet rs=m.getImportedKeys(null,"public",t.name)) {
                while(rs.next()) {
                    String target=rs.getString("PKTABLE_NAME");if(!tables.containsKey(target))continue;
                    String key=rs.getString("FK_NAME")+"|"+target;
                    group.computeIfAbsent(key,k->new TreeMap<>()).put(rs.getShort("KEY_SEQ"),
                         new String[]{rs.getString("FKCOLUMN_NAME"),rs.getString("PKCOLUMN_NAME")});
                }
            }
            for(var e:group.entrySet()) {
                String target=e.getKey().substring(e.getKey().indexOf('|')+1);
                t.fks.add(new Rel(t.name,target,new ArrayList<>(e.getValue().values()),false));
            }
        }
    }
    public Collection<Table> all(){return Collections.unmodifiableCollection(tables.values());}
    public Table table(String name) { Table t=tables.get(name);if(t==null || t.cols.isEmpty())throw new IllegalArgumentException("Tabla no disponible: "+name);return t;}
    public int count(){int n=0;for(Table t:tables.values())if(!t.cols.isEmpty())n++;return n;}
    public List<Rel> relations(){
        List<Rel> rels=new ArrayList<>();for(Table t:all())rels.addAll(t.fks);
        for(Table src:all()) for(Table dst:all()) {
            if(src==dst || dst.pk.size()!=1 || src.cols.isEmpty())continue;
            String pk=dst.pk.get(0);
            List<String> candidates=List.of("id_"+dst.name,dst.name+"_id","cod_"+dst.name,"codigo_"+dst.name,dst.name+"_codigo",dst.name+"_"+pk);
            for(String name:candidates){
                if(src.cols.stream().noneMatch(c->c.name.equalsIgnoreCase(name)))continue;
                final String found=name;
                if(rels.stream().anyMatch(r->r.source.equals(src.name)&&r.target.equals(dst.name)&&r.pairs.stream().anyMatch(p->p[0].equals(found))))break;
                rels.add(new Rel(src.name,dst.name,List.<String[]>of(new String[]{name,pk}),true));break;
            }
        }
        List<String> preferred=List.of("detalle_nota:nota_ingreso","detalle_nota:producto","nota_ingreso:proveedor","nota_ingreso:encargado","nota_ingreso:transportista","nota_ingreso:factura","guia_remision:nota_ingreso","observacion_nota:nota_ingreso","factura:proveedor","guia_remision:transportista");
        rels.sort(Comparator.<Rel>comparingInt(r->r.inferred?1:0).thenComparingInt(r->{int x=preferred.indexOf(r.source+":"+r.target);return x<0?999:x;}).thenComparing(r->r.source+":"+r.target));
        return rels;
    }
    public static String q(String s){return "\""+s.replace("\"","\"\"")+"\"";}
}
