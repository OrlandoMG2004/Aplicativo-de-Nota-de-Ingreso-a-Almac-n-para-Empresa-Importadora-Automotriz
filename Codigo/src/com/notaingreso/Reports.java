package com.notaingreso;

import java.sql.SQLException;
import java.util.*;

/** 6 JOIN + 4 listados, construidos únicamente con claves y columnas detectadas. */
public final class Reports {
    public record Report(String id,String title,String description,boolean join,boolean inferred,String sql,boolean available) { }
    private Reports() { }
    public static List<Report> define(Schema schema){
        List<Schema.Rel> rels=schema.relations();List<Report> out=new ArrayList<>();
        for(int i=0;i<6;i++){
            String id="R%02d".formatted(i+1);
            if(rels.isEmpty()){out.add(new Report(id,"Relación "+(i+1),"No se detectaron relaciones",true,false,"",false));continue;}
            Schema.Rel rel=rels.get(i%rels.size());int v=(i/rels.size())%3;
            String prefix=v==0?"Detalle relacionado":v==1?"Resumen por referencia":"Últimos registros relacionados";
            String title=prefix+": "+Schema.TABLES.get(rel.source())+" / "+Schema.TABLES.get(rel.target());
            out.add(new Report(id,title,"Cruce SQL entre "+rel.source()+" y "+rel.target(),true,rel.inferred(),joinSql(schema,rel,v),true));
        }
        int n=7;for(String t:List.of("producto","proveedor","nota_ingreso","factura")){
            Schema.Table table=schema.table(t);
            String order=table.pk.isEmpty()?"":(" ORDER BY "+String.join(",",table.pk.stream().map(Schema::q).toList())+" DESC");
            out.add(new Report("R%02d".formatted(n++),"Listado: "+table.label,"Datos originales de "+table.name,false,false,
                    "SELECT * FROM public."+Schema.q(t)+order+" LIMIT 500",true));
        }
        return out;
    }
    private static String joinSql(Schema schema,Schema.Rel rel,int variant){
        Schema.Table src=schema.table(rel.source()),dst=schema.table(rel.target());
        String ref=dst.pk.isEmpty()?rel.pairs().get(0)[1]:dst.pk.get(0);
        String label=ref;
        for(String s:List.of("nombre","nombre_producto","nombre_proveedor","razon_social","descripcion","nombres","placa","codigo","numero","ruc")) {
            if(dst.cols.stream().anyMatch(c->c.name().equals(s))){label=s;break;}
        }
        List<String> on=new ArrayList<>();for(String[] p:rel.pairs())on.add("a."+Schema.q(p[0])+" = b."+Schema.q(p[1]));
        String onSql=String.join(" AND ",on);
        String a="public."+Schema.q(rel.source()),b="public."+Schema.q(rel.target());
        if(variant==1){
            return "SELECT b."+Schema.q(ref)+"::text AS id_referencia, b."+Schema.q(label)+"::text AS descripcion, COUNT(a.*) AS cantidad FROM "+b+" b LEFT JOIN "+a+" a ON "+onSql+
                    " GROUP BY b."+Schema.q(ref)+",b."+Schema.q(label)+" ORDER BY cantidad DESC LIMIT 500";
        }
        String join=variant==2?"INNER JOIN":"LEFT JOIN";
        String order=src.pk.isEmpty()?"":" ORDER BY "+String.join(",",src.pk.stream().map(s->"a."+Schema.q(s)+" DESC NULLS LAST").toList());
        return "SELECT a.*, b."+Schema.q(label)+"::text AS descripcion_relacionada FROM "+a+" a "+join+" "+b+" b ON "+onSql+order+" LIMIT 500";
    }
    public static String exportScript(List<Report> reports){
        StringBuilder sb=new StringBuilder("-- NOTA DE INGRESO A ALMACÉN - CONSULTAS PARA GDI 2026\n-- 6 JOIN, 4 listados. Relaciones inferidas requieren validacion documental.\n\n");
        for(Report r:reports){sb.append("-- ").append(r.id()).append(" | ").append(r.title()).append('\n');
            if(r.inferred())sb.append("-- AVISO: relación inferida por nombre; verificar antes de entregar.\n");
            sb.append(r.available()?r.sql()+";":"-- No disponible: relación ausente.").append("\n\n");}
        return sb.toString();
    }
}
