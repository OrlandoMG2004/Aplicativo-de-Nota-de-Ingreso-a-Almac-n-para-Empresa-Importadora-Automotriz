package com.notaingreso;

/** Pruebas automáticas sin conexión real a PostgreSQL y sin JUnit. */
public final class Smoke {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);System.out.println("[OK] "+msg);}
    public static void main(String[] args){
        check(Schema.TABLES.size()==9,"Nueve módulos definidos");
        check(Schema.q("a\"b").equals("\"a\"\"b\""),"Identificadores SQL escapados");
        check(Repo.csvField("=1+1").equals("\"'=1+1\""),"CSV protegido contra fórmulas Excel");
        check(Repo.csvField("linea\"dos").equals("\"linea\"\"dos\""),"CSV escapado correctamente");
        check(Main.APP_TITLE.equals("Aplicativo de Nota de Ingreso a Almacén para Empresa Importadora Automotriz"),"Título académico exacto");
        check(new DbConfig().database.equals("bd_nota_ingreso"),"Base predeterminada neutra");
        check(DbConfig.path().getParent().getFileName().toString().equals(".nota-ingreso-almacen"),"Configuración independiente");
        check(Main.class.getResource("/assets/logo_horizontal.png")==null,"Sin recurso gráfico comercial");
        System.out.println("PRUEBAS ESTÁTICAS APROBADAS (sin conexión a PostgreSQL)");
    }
}
