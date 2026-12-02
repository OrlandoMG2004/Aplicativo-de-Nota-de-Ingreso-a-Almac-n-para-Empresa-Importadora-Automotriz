package com.notaingreso;

import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Aplicación académica de escritorio Windows (Java Swing). */
public final class Main extends JFrame {
    public static final String APP_TITLE="Aplicativo de Nota de Ingreso a Almacén para Empresa Importadora Automotriz";
    private static final String SHORT_TITLE="Nota de Ingreso a Almacén";
    private static String dialogTitle(String context){return context+" · "+APP_TITLE;}
    private final DbConfig config=DbConfig.load();
    private Repo repo=new Repo(config);
    private Schema schema;
    private boolean connected=false;
    private final boolean previewMode;
    private JPanel sidebar,bodyHolder,navHolder;
    private JLabel pageTitle, breadcrumb, statusLabel, footerInfo;
    private JScrollPane mainScroll;
    private final Map<String,JButton> navButtons=new LinkedHashMap<>();
    private String activeView="dashboard", activeTable="producto";
    private int requestToken=0,tablePage=0,tablePageSize=25,pageLoadVersion=0;
    private String searchValue="";
    private Repo.Page currentPage;
    private JTable currentTableUI;
    private JLabel currentPageLabel;
    private javax.swing.Timer searchTimer;
    private List<Reports.Report> reports=List.of();
    private Reports.Report chosenReport;
    private Repo.Data chosenReportData;

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings","on");
        System.setProperty("swing.aatext","true");
        boolean preview=Arrays.asList(args).contains("--vista-previa");
        // Instalación automática: solo en la distribución con motor privado incluido.
        if(Arrays.asList(args).contains("--preparar-bd") || Arrays.asList(args).contains("--detener-bd")) {
            try {
                if(!LocalDatabase.available())throw new IOException("El motor PostgreSQL privado no está incluido.");
                if(Arrays.asList(args).contains("--detener-bd"))LocalDatabase.stopExisting();
                else try(LocalDatabase db=LocalDatabase.start()) { /* comprobar y cerrar antes de iniciar la interfaz */ }
                System.exit(0);
            }catch(Exception e){JOptionPane.showMessageDialog(null,e.getMessage(),APP_TITLE,JOptionPane.ERROR_MESSAGE);System.exit(1);}
        }
        SwingUtilities.invokeLater(()->{Main a=new Main(preview);a.setVisible(true);if(!preview)SwingUtilities.invokeLater(()->{
            if(LocalDatabase.available()&&!Arrays.asList(args).contains("--conexion-manual"))a.startLocalDatabase();
            else a.showConnectionDialog();
        });});
    }
    public Main(boolean preview) {
        super(APP_TITLE);previewMode=preview;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);setMinimumSize(new Dimension(1100,690));setSize(1510,920);setLocationRelativeTo(null);
        buildShell();showDashboard();
        addWindowListener(new WindowAdapter(){@Override public void windowClosing(WindowEvent e){config.clearSecret();}});
    }
    private static JPanel clear(LayoutManager l){JPanel p=new JPanel(l);p.setOpaque(false);return p;}
    private static JPanel space(int height){JPanel p=clear(new BorderLayout());p.setPreferredSize(new Dimension(1,height));p.setMaximumSize(new Dimension(5000,height));return p;}
    private static JComponent wrap(Component inner,int top,int left,int bottom,int right){JPanel p=clear(new BorderLayout());p.setBorder(new EmptyBorder(top,left,bottom,right));p.add(inner,BorderLayout.CENTER);return p;}
    private static void sizeWidth(JComponent c,int w,int h){c.setPreferredSize(new Dimension(w,h));c.setMaximumSize(new Dimension(Short.MAX_VALUE,h));}
    private static void alignLeft(JComponent c){c.setAlignmentX(Component.LEFT_ALIGNMENT);}
    private static String pretty(Object s){return s==null?"—":s.toString();}
    private static String number(long n){return String.format(Locale.US,"%,d",n);}

    private void buildShell(){
        JPanel root=new JPanel(new BorderLayout());root.setBackground(Theme.BG);setContentPane(root);
        sidebar=new JPanel(new BorderLayout());sidebar.setBackground(Theme.NAVY);sidebar.setPreferredSize(new Dimension(255,0));root.add(sidebar,BorderLayout.WEST);
        Theme.RoundPanel identity=new Theme.RoundPanel(new Color(22,38,59),16);identity.setLayout(new BorderLayout());
        identity.setBorder(new EmptyBorder(16,13,15,13));
        JLabel brandName=Theme.text("<html><div style='text-align:left'>Aplicativo de Nota de<br>Ingreso a Almacén para<br>Empresa Importadora<br>Automotriz</div></html>",15,Color.WHITE,true);
        identity.add(brandName,BorderLayout.CENTER);
        JPanel brand=clear(new BorderLayout());brand.setBorder(new EmptyBorder(18,18,14,18));brand.add(identity,BorderLayout.CENTER);
        JLabel caption=Theme.text("PROYECTO ACADÉMICO · GDI 2026",10,new Color(162,179,202),true);caption.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel brandArea=clear(new BorderLayout());brandArea.add(brand,BorderLayout.CENTER);brandArea.add(wrap(caption,0,5,13,5),BorderLayout.SOUTH);
        sidebar.add(brandArea,BorderLayout.NORTH);
        navHolder=new JPanel();navHolder.setOpaque(false);navHolder.setLayout(new BoxLayout(navHolder,BoxLayout.Y_AXIS));
        JPanel sideInner=clear(new BorderLayout());sideInner.add(navHolder,BorderLayout.NORTH);
        JScrollPane navScroll=Theme.scroll(sideInner);navScroll.getViewport().setBackground(Theme.NAVY);navScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sidebar.add(navScroll,BorderLayout.CENTER);
        JPanel sideFooter=clear(new BorderLayout(12,0));sideFooter.setBorder(new EmptyBorder(18,16,18,14));
        Theme.RoundPanel avatar=new Theme.RoundPanel(Theme.RED,14);avatar.setLayout(new GridBagLayout());avatar.setPreferredSize(new Dimension(36,36));avatar.add(Theme.text("NI",12,Color.WHITE,true));sideFooter.add(avatar,BorderLayout.WEST);
        JPanel footTexts=clear(new GridLayout(2,1,0,1));footTexts.add(Theme.text("Nota de ingreso",11,Color.WHITE,true));footTexts.add(Theme.text("Escritorio · Java 21",10,new Color(142,166,195),false));sideFooter.add(footTexts,BorderLayout.CENTER);
        JLabel dot=Theme.text("●",15,new Color(38,211,150),true);sideFooter.add(dot,BorderLayout.EAST);
        sidebar.add(sideFooter,BorderLayout.SOUTH);
        JPanel area=new JPanel(new BorderLayout());area.setBackground(Theme.BG);root.add(area,BorderLayout.CENTER);
        JPanel top=new JPanel(new BorderLayout());top.setBackground(Color.WHITE);top.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0,0,1,0,Theme.LINE),new EmptyBorder(16,32,15,32)));
        JPanel titles=clear(new GridLayout(2,1,0,3));breadcrumb=Theme.text(SHORT_TITLE+"  /  Panel general",11,new Color(135,153,176),false);pageTitle=Theme.text("Panel general",23,Theme.INK,true);titles.add(breadcrumb);titles.add(pageTitle);top.add(titles,BorderLayout.WEST);
        JPanel right=clear(new FlowLayout(FlowLayout.RIGHT,14,4));
        statusLabel=Theme.text("●  Sin conexión",11,Theme.RED,true);right.add(statusLabel);right.add(Theme.text(LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy",new Locale("es","PE"))),11,Theme.MUTED,false));
        Theme.Button settings=new Theme.Button("Configurar BD",new Color(241,245,250),Theme.INK);settings.addActionListener(e->showConnectionDialog());right.add(settings);top.add(right,BorderLayout.EAST);area.add(top,BorderLayout.NORTH);
        bodyHolder=new JPanel(new BorderLayout());bodyHolder.setBackground(Theme.BG);mainScroll=Theme.scroll(bodyHolder);area.add(mainScroll,BorderLayout.CENTER);
        JPanel statusBar=new JPanel(new BorderLayout());statusBar.setBackground(Color.WHITE);statusBar.setBorder(new EmptyBorder(11,30,10,30));
        footerInfo=Theme.text("Preparado para conectarse a PostgreSQL",11,Theme.MUTED,false);statusBar.add(footerInfo,BorderLayout.WEST);
        statusBar.add(Theme.text("Proyecto académico GDI · Java 21 · 2026",10,new Color(161,174,192),false),BorderLayout.EAST);
        area.add(statusBar,BorderLayout.SOUTH);navBuild();
    }
    private void navBuild(){
        navHolder.removeAll();navButtons.clear();navHolder.add(space(15));
        navCaption("PRINCIPAL"); navButton("dashboard","Panel general","dashboard",()->showDashboard());
        navCaption("MÓDULOS DE GESTIÓN");
        for(var e:Schema.TABLES.entrySet()){
            String name=e.getKey();String iconName=switch(name){case "producto"->"producto";case "proveedor"->"proveedor";case "nota_ingreso"->"guia";case "detalle_nota"->"detalle";case "factura"->"factura";case "guia_remision"->"transporte";case "encargado"->"encargado";case "transportista"->"transporte";default->"observacion";};
            navButton(name,e.getValue(),iconName,()->showTable(name));
        }
        navCaption("ANÁLISIS Y SISTEMA");navButton("reports","Reportes SQL","reportes",this::showReports);
        navButton("audit","Auditoría / procedimientos","auditoria",this::showAudit);
        navButton("status","Estado del sistema","dashboard",this::showStatus);
        navButton("config","Configuración BD","ajustes",this::showConnectionDialog);
        navHolder.add(space(24));navHolder.revalidate();navHolder.repaint();
    }
    private void navCaption(String str){
        JPanel cap=clear(new FlowLayout(FlowLayout.LEFT,0,0));cap.setBorder(new EmptyBorder(21,19,8,0));
        cap.add(Theme.text(str,9,new Color(114,146,185),true));
        cap.setAlignmentX(Component.CENTER_ALIGNMENT);cap.setPreferredSize(new Dimension(225,56));cap.setMaximumSize(new Dimension(225,56));navHolder.add(cap);
    }
    private void navButton(String id,String label,String glyph,Runnable action){
        Theme.RoundPanel line=new Theme.RoundPanel(id.equals(activeView)?new Color(54,32,51):Theme.NAVY,12);
        line.setLayout(new BorderLayout(9,0));line.setBorder(new EmptyBorder(12,10,12,8));
        JLabel ic=new JLabel(new Theme.Symbol(glyph,18,id.equals(activeView)?new Color(251,81,98):new Color(141,170,204)));
        JLabel name=Theme.text(label,12,id.equals(activeView)?Color.WHITE:new Color(190,205,225),true);
        line.add(ic,BorderLayout.WEST);line.add(name,BorderLayout.CENTER);
        // Espacio para que el nombre del módulo no se corte en pantallas pequeñas.
        line.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        line.addMouseListener(new MouseAdapter(){public void mouseEntered(MouseEvent e){if(!id.equals(activeView))line.base=new Color(21,40,63);line.repaint();}
            public void mouseExited(MouseEvent e){if(!id.equals(activeView))line.base=Theme.NAVY;line.repaint();}
            public void mouseClicked(MouseEvent e){action.run();}});
        line.setMaximumSize(new Dimension(215,43));line.setPreferredSize(new Dimension(195,43));line.setAlignmentX(Component.CENTER_ALIGNMENT);
        navHolder.add(wrap(line,1,8,1,8));
    }
    private void setView(String id,String title){activeView=id;pageTitle.setText(title);breadcrumb.setText(SHORT_TITLE+"  /  "+title);navBuild();}
    private JPanel page(){JPanel p=clear(new BorderLayout());p.setBorder(new EmptyBorder(28,30,30,30));return p;}
    private void showPage(JComponent c){bodyHolder.removeAll();bodyHolder.add(c,BorderLayout.CENTER);bodyHolder.revalidate();bodyHolder.repaint();SwingUtilities.invokeLater(()->mainScroll.getVerticalScrollBar().setValue(0));}
    private JLabel heading(String text){return Theme.text(text,19,Theme.INK,true);}
    private JLabel sub(String text){return Theme.text(text,12,Theme.MUTED,false);}
    private void status(boolean online){connected=online;statusLabel.setText(online?"●  PostgreSQL conectado":previewMode?"●  VISTA PREVIA (sin BD)":"●  Sin conexión");statusLabel.setForeground(online?Theme.GREEN:Theme.RED);footerInfo.setText(online?"Conectado a "+config.database+"   ·   PostgreSQL vía JDBC":"Sin conexión; configura los datos de PostgreSQL.");}
    private static JPanel sectionTitle(String name,String descr){JPanel p=clear(new GridLayout(2,1,0,4));p.add(Theme.text(name,19,Theme.INK,true));p.add(Theme.text(descr,12,Theme.MUTED,false));return p;}
    private JPanel card(){Theme.RoundPanel c=new Theme.RoundPanel(Color.WHITE,18);c.shadow=true;return c;}
    private JPanel horizontalWith(JComponent left,JComponent right){JPanel p=clear(new BorderLayout());p.add(left,BorderLayout.WEST);p.add(right,BorderLayout.EAST);p.setMaximumSize(new Dimension(Short.MAX_VALUE,68));return p;}
    private void bgWork(Callable<?> job,Consumer<Object> done){
        new SwingWorker<Object,Void>(){
            @Override protected Object doInBackground() throws Exception{return job.call();}
            @Override protected void done(){try{Object out=get();done.accept(out);}catch(Exception e){Throwable t=e.getCause()==null?e:e.getCause();error(t);}}
        }.execute();
    }
    private void error(Throwable e){
        String msg=e.getMessage()==null?e.toString():e.getMessage();
        if(e instanceof SQLException s){
            switch(s.getSQLState()==null?"":s.getSQLState()){
                case "23503"->msg="No se puede eliminar o cambiar: existen registros relacionados (clave foránea).";
                case "23505"->msg="Ya existe un registro con ese código (clave única).";
                case "23502"->msg="Falta completar un campo obligatorio.";
                case "22001"->msg="Uno de los textos supera el tamaño permitido.";
                case "23514"->msg="PostgreSQL rechazó los datos por una validación.";
                case "28P01"->msg="La contraseña de PostgreSQL no es válida.";
                default->{}
            }
        }
        JOptionPane.showMessageDialog(this,"No se pudo completar la operación:\n"+msg,dialogTitle("Aviso"),JOptionPane.ERROR_MESSAGE);
    }
    private void info(String text){JOptionPane.showMessageDialog(this,text,APP_TITLE,JOptionPane.INFORMATION_MESSAGE);}
    private void notConnected(){info("Configura primero PostgreSQL para utilizar este módulo.");showConnectionDialog();}

    // =================== PANEL PRINCIPAL ===================
    private void showDashboard(){setView("dashboard","Panel general");int token=++requestToken;
        JPanel shell=page();JPanel col=clear(new BorderLayout(0,22));shell.add(col,BorderLayout.NORTH);
        JPanel hero=new JPanel(new BorderLayout(34,0)){
            @Override protected void paintComponent(Graphics g){Graphics2D d=(Graphics2D)g.create();d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp=new GradientPaint(0,0,Theme.NAVY,getWidth(),getHeight(),new Color(59,12,34));d.setPaint(gp);d.fillRoundRect(0,0,getWidth(),getHeight(),23,23);
                d.setColor(new Color(255,255,255,15));d.setStroke(new BasicStroke(1.2f));d.drawOval(getWidth()-430,-330,520,520);d.dispose();super.paintComponent(g);}
        };hero.setOpaque(false);hero.setBorder(new EmptyBorder(29,35,29,35));hero.setPreferredSize(new Dimension(1100,255));
        JPanel heroLeft=clear(new BorderLayout(0,15));
        JPanel textBlock=Theme.vbox(10);JLabel over=Theme.text("S I S T E M A   D E   G E S T I Ó N   •   2 0 2 6",11,new Color(255,124,140),true);
        JLabel headline=Theme.text("<html>Aplicativo de Nota de Ingreso a Almacén<br>para Empresa Importadora Automotriz</html>",27,Color.WHITE,true);
        JLabel descr=Theme.text("<html>Gestiona productos, proveedores, documentos de ingreso y reportes.<br>Conexión directa a PostgreSQL mediante JDBC.</html>",13,new Color(187,204,226),false);
        for(JComponent c:List.of(over,headline,descr)){alignLeft(c);textBlock.add(c);textBlock.add(space(7));}
        heroLeft.add(textBlock,BorderLayout.NORTH);
        JPanel heroBtns=Theme.hbox(10);JButton products=Theme.primary("Administrar productos  →");products.addActionListener(e->showTable("producto"));JButton rep=Theme.neutral("Explorar reportes");rep.addActionListener(e->showReports());heroBtns.add(products);heroBtns.add(rep);heroLeft.add(heroBtns,BorderLayout.SOUTH);
        hero.add(heroLeft,BorderLayout.CENTER);
        col.add(hero,BorderLayout.NORTH);
        JPanel rest=clear(new BorderLayout(0,19));rest.setBorder(new EmptyBorder(20,0,0,0));col.add(rest,BorderLayout.CENTER);
        JPanel stats=clear(new GridLayout(1,4,15,0));
        String[] labels={"Productos","Proveedores","Notas de ingreso","Reportes disponibles"};String[] glyph={"producto","proveedor","guia","reportes"};
        JLabel[] numbers=new JLabel[4];
        for(int i=0;i<4;i++){
            JPanel card=card();card.setLayout(new BorderLayout(10,0));card.setBorder(new EmptyBorder(21,22,21,18));
            JPanel t=Theme.vbox(8);JLabel name=Theme.text(labels[i],12,Theme.MUTED,false);numbers[i]=Theme.text("—",30,Theme.INK,true);t.add(name);t.add(space(5));t.add(numbers[i]);t.add(space(5));t.add(Theme.text(i==3?"Consultas SQL GDI":"Catálogo conectado",10,Theme.MUTED,false));
            card.add(t,BorderLayout.CENTER);Theme.RoundPanel iconBox=new Theme.RoundPanel(i%2==0?new Color(252,236,239):new Color(233,242,254),14);
            iconBox.setLayout(new GridBagLayout());iconBox.setPreferredSize(new Dimension(48,48));iconBox.add(new JLabel(new Theme.Symbol(glyph[i],22,i%2==0?Theme.RED:new Color(53,100,169))));card.add(iconBox,BorderLayout.EAST);stats.add(card);
        }
        stats.setPreferredSize(new Dimension(1120,120));rest.add(stats,BorderLayout.NORTH);
        JPanel sh=horizontalWith(sectionTitle("Módulos del sistema","Accede a los registros reales del almacén."),Theme.text("9 TABLAS",11,Theme.MUTED,true));sh.setPreferredSize(new Dimension(1120,55));
        JPanel modulesArea=clear(new BorderLayout(0,13));modulesArea.add(sh,BorderLayout.NORTH);
        JPanel moduleGrid=clear(new GridLayout(3,3,14,14));
        for(var ent:Schema.TABLES.entrySet()){
            String k=ent.getKey();Theme.RoundPanel m= new Theme.RoundPanel(Color.WHITE,16);m.shadow=true;m.setLayout(new BorderLayout(13,0));m.setBorder(new EmptyBorder(16,16,16,16));m.setPreferredSize(new Dimension(150,78));
            Theme.RoundPanel badge=new Theme.RoundPanel(new Color(241,245,250),13);badge.setPreferredSize(new Dimension(46,46));badge.setLayout(new GridBagLayout());badge.add(new JLabel(new Theme.Symbol(symbol(k),20,Theme.INK)));m.add(badge,BorderLayout.WEST);
            JPanel labelsBox=clear(new GridLayout(2,1,0,4));labelsBox.add(Theme.text(ent.getValue(),13,Theme.INK,true));JLabel cnt=Theme.text("Abrir y administrar  →",11,Theme.MUTED,false);labelsBox.add(cnt);m.add(labelsBox,BorderLayout.CENTER);
            m.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));m.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){showTable(k);}});
            moduleGrid.add(m);
        }
        modulesArea.add(moduleGrid,BorderLayout.CENTER);rest.add(modulesArea,BorderLayout.CENTER);showPage(shell);
        if(previewMode){numbers[0].setText("4");numbers[1].setText("1");numbers[2].setText("2");numbers[3].setText("10");status(false);return;}
        if(!connected)return;
        bgWork(()->{Map<String,Long> sums=repo.summary(schema);int available=Reports.define(schema).stream().mapToInt(r->r.available()?1:0).sum();return new Object[]{sums,available};},out->{
            if(token!=requestToken || !activeView.equals("dashboard"))return;
            Object[] result=(Object[])out;@SuppressWarnings("unchecked") Map<String,Long> counts=(Map<String,Long>)result[0];
            numbers[0].setText(number(counts.getOrDefault("producto",0L)));numbers[1].setText(number(counts.getOrDefault("proveedor",0L)));
            numbers[2].setText(number(counts.getOrDefault("nota_ingreso",0L)));numbers[3].setText(String.valueOf(result[1]));
        });
    }
    private String symbol(String name){return switch(name){case "producto"->"producto";case "proveedor"->"proveedor";case "factura"->"factura";case "encargado"->"encargado";case "transportista","guia_remision"->"transporte";case "detalle_nota"->"detalle";case "observacion_nota"->"observacion";default->"guia";};}

    // =================== CRUD POR TABLA ===================
    private void showTable(String name){
        if(!connected){if(previewMode){info("Vista previa: conecta PostgreSQL para consultar datos.");return;}notConnected();return;}
        activeTable=name;tablePage=0;searchValue="";renderTable();
    }
    private void renderTable(){Schema.Table t=schema.table(activeTable);setView(activeTable,t.label);int token=++requestToken;currentPage=null;
        JPanel shell=page();JPanel section=Theme.vbox(13);shell.add(section,BorderLayout.NORTH);
        JPanel intro=horizontalWith(sectionTitle(t.label,"Gestiona los datos de public."+t.name+" en "+config.database+"."),Theme.text(t.cols.size()+" COLUMNAS",11,Theme.MUTED,true));
        alignLeft(intro);section.add(intro);section.add(space(16));
        JPanel tools=clear(new BorderLayout());
        JTextField search=Theme.field();search.setText(searchValue);search.setPreferredSize(new Dimension(310,42));search.setToolTipText("Buscar en todas las columnas del módulo");
        tools.add(search,BorderLayout.WEST);JPanel acts=Theme.hbox(9);
        JButton csv=Theme.neutral("↓ Exportar CSV");csv.addActionListener(e->saveCurrentCsv());
        JButton refresh=Theme.neutral("↻ Actualizar");refresh.addActionListener(e->loadTable(token));
        JButton create=Theme.primary("+ Nuevo registro");create.addActionListener(e->form(t,null));
        acts.add(csv);acts.add(refresh);acts.add(create);tools.add(acts,BorderLayout.EAST);alignLeft(tools);section.add(tools);section.add(space(8));
        JPanel white=card();white.setLayout(new BorderLayout());white.setBorder(new EmptyBorder(4,4,4,4));
        currentTableUI=new JTable();Theme.styleTable(currentTableUI);currentTableUI.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane tableScroll=Theme.scroll(currentTableUI);tableScroll.setPreferredSize(new Dimension(890,380));tableScroll.getViewport().setBackground(Color.WHITE);
        white.add(tableScroll,BorderLayout.CENTER);
        JPanel bottom=clear(new BorderLayout());bottom.setBorder(new EmptyBorder(11,13,10,13));
        JPanel rowActions=Theme.hbox(9);JButton edit=Theme.secondary("Editar seleccionado");edit.addActionListener(e->actionSelected(t,false));
        JButton del=Theme.secondary("Eliminar seleccionado");del.setForeground(Theme.RED_DARK);del.addActionListener(e->actionSelected(t,true));
        if(!t.editable()){edit.setEnabled(false);del.setEnabled(false);}
        rowActions.add(edit);rowActions.add(del);currentPageLabel=Theme.text("Cargando registros...",11,Theme.MUTED,false);rowActions.add(wrap(currentPageLabel,11,6,0,0));bottom.add(rowActions,BorderLayout.WEST);
        JPanel pager=Theme.hbox(7);JButton before=Theme.neutral("← Anterior"),next=Theme.neutral("Siguiente →");
        before.addActionListener(e->{if(tablePage>0){tablePage--;loadTable(token);}});
        next.addActionListener(e->{if(currentPage!=null&&(tablePage+1)*tablePageSize<currentPage.data().total()){tablePage++;loadTable(token);}});
        pager.add(before);pager.add(next);bottom.add(pager,BorderLayout.EAST);white.add(bottom,BorderLayout.SOUTH);
        section.add(white);showPage(shell);
        searchTimer=new javax.swing.Timer(330,e->{tablePage=0;searchValue=search.getText();loadTable(token);});searchTimer.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){searchTimer.restart();}public void removeUpdate(DocumentEvent e){searchTimer.restart();}public void changedUpdate(DocumentEvent e){searchTimer.restart();}});
        loadTable(token);
    }
    private void loadTable(int token){int version=++pageLoadVersion;String key=activeTable;Schema.Table table=schema.table(key);String filter=searchValue;int ofs=tablePage*tablePageSize;
        bgWork(()->repo.page(table,tablePageSize,ofs,filter),out->{
            if(token!=requestToken || version!=pageLoadVersion || !activeView.equals(key))return;
            currentPage=(Repo.Page)out;Repo.Data d=currentPage.data();
            String[] heads=d.columns().stream().map(s->s.replace('_',' ').toUpperCase(Locale.ROOT)).toArray(String[]::new);
            DefaultTableModel model=new DefaultTableModel(heads,0){@Override public boolean isCellEditable(int r,int c){return false;}};
            for(Map<String,Object> r:d.rows())model.addRow(d.columns().stream().map(k->pretty(r.get(k))).toArray());
            currentTableUI.setModel(model);Theme.styleTable(currentTableUI);
            for(int i=0;i<d.columns().size();i++)currentTableUI.getColumnModel().getColumn(i).setPreferredWidth(Math.max(155,Math.min(270,30+d.columns().get(i).length()*12)));
            long start=d.total()==0?0:ofs+1,end=Math.min(d.total(),ofs+d.rows().size());currentPageLabel.setText(number(start)+"–"+number(end)+" de "+number(d.total())+" registros");
        });
    }
    private void actionSelected(Schema.Table t,boolean delete){int row=currentTableUI.getSelectedRow();if(row<0||currentPage==null||row>=currentPage.data().rows().size()){
            info("Selecciona primero una fila de la tabla.");return;}
        Map<String,Object> original=currentPage.data().rows().get(row);
        if(delete){
            String id=t.pk.stream().map(k->pretty(original.get(k))).reduce((a,b)->a+" / "+b).orElse("");
            int answer=JOptionPane.showConfirmDialog(this,"¿Eliminar el registro «"+id+"»?\n\nEsta operación se guardará en PostgreSQL y puede activar los triggers.",dialogTitle("Confirmar eliminación"),JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE);
            if(answer!=JOptionPane.YES_OPTION)return;
            bgWork(()->{repo.delete(t,original);return "Registro eliminado correctamente.";},obj->{info((String)obj);renderTable();});
        } else form(t,original);
    }
    private record ComboValue(String key,String display){@Override public String toString(){return display;}}
    private void form(Schema.Table table,Map<String,Object> original){
        JDialog modal=new JDialog(this,dialogTitle((original==null?"Nuevo registro":"Editar registro")+" · "+table.label),Dialog.ModalityType.APPLICATION_MODAL);
        modal.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);modal.setMinimumSize(new Dimension(610,470));
        JPanel all=new JPanel(new BorderLayout());all.setBackground(Theme.BG);modal.setContentPane(all);
        JPanel head=new JPanel(new BorderLayout());head.setBackground(Color.WHITE);head.setBorder(new EmptyBorder(23,28,20,28));
        JPanel headTexts=clear(new GridLayout(3,1,0,4));headTexts.add(Theme.text("GESTIÓN DE REGISTROS",10,Theme.RED,true));
        headTexts.add(Theme.text((original==null?"Nuevo registro":"Editar registro")+"  ·  "+table.label,20,Theme.INK,true));
        headTexts.add(Theme.text("Campos obligatorios marcados con *. Las claves primarias no se editan.",11,Theme.MUTED,false));
        head.add(headTexts,BorderLayout.CENTER);all.add(head,BorderLayout.NORTH);
        JPanel grid=new JPanel(new GridBagLayout());grid.setOpaque(false);grid.setBorder(new EmptyBorder(21,26,21,26));
        Map<String,JComponent> fields=new LinkedHashMap<>();int index=0;
        for(Schema.Col col:table.cols){
            boolean locked=original!=null && table.pk.contains(col.name());if(col.generated()|| (original==null && col.auto()))continue;
            JPanel cell=Theme.vbox(7);String label=col.name().replace('_',' ');
            JLabel caption=Theme.text(label+(col.required()?" *":""),12,Theme.INK,true);caption.setAlignmentX(Component.LEFT_ALIGNMENT);cell.add(caption);cell.add(space(6));
            JComponent editor;
            Schema.Rel foreign=null;
            for(Schema.Rel rel:table.fks)if(rel.pairs().size()==1 && rel.pairs().get(0)[0].equals(col.name())){foreign=rel;break;}
            if(foreign!=null && !locked){
                Schema.Table target=schema.table(foreign.target());String key=foreign.pairs().get(0)[1];
                String display=target.cols.stream().map(Schema.Col::name).filter(s->List.of("razon_social","nombre","descripcion","nombres","placa","ruc","dni").contains(s)).findFirst().orElse(key);
                JComboBox<ComboValue> combo=new JComboBox<>();combo.setFont(Theme.font(12,false));combo.addItem(new ComboValue("","— Seleccionar —"));
                try{for(var e:repo.choices(target.name,key,display).entrySet())combo.addItem(new ComboValue(e.getKey(),e.getValue()));}catch(SQLException e){/* Se admite escritura directa si falta la tabla relacionada */}
                if(combo.getItemCount()>1){
                    String value=original==null?"":pretty(original.get(col.name()));
                    for(int i=0;i<combo.getItemCount();i++){if(combo.getItemAt(i).key().equals(value)){combo.setSelectedIndex(i);break;}}
                    editor=combo;
                } else {editor=Theme.field();}
            } else editor=Theme.field();
            if(editor instanceof JTextField text){text.setPreferredSize(new Dimension(310,39));
                if(original!=null){Object v=original.get(col.name());if(v!=null)text.setText(v.toString());}if(locked){text.setEditable(false);text.setBackground(new Color(242,246,252));}
            }
            editor.setMaximumSize(new Dimension(500,42));editor.setAlignmentX(Component.LEFT_ALIGNMENT);cell.add(editor);cell.add(space(4));
            JLabel datatype=Theme.text(col.type()+(locked?" · clave primaria":""),10,Theme.MUTED,false);datatype.setAlignmentX(Component.LEFT_ALIGNMENT);cell.add(datatype);
            GridBagConstraints gc=new GridBagConstraints();gc.gridx=index%2;gc.gridy=index/2;gc.weightx=1;gc.fill=GridBagConstraints.HORIZONTAL;gc.anchor=GridBagConstraints.NORTHWEST;gc.insets=new Insets(0,0,20,17);grid.add(cell,gc);
            fields.put(col.name(),editor);index++;
        }
        // Última fila ocupa espacio flexible para mantener alineación superior.
        GridBagConstraints filler=new GridBagConstraints();filler.gridx=0;filler.gridy=(index+1)/2;filler.weighty=1;grid.add(Box.createVerticalGlue(),filler);
        JScrollPane scroll=Theme.scroll(grid);scroll.getViewport().setBackground(Theme.BG);all.add(scroll,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,9,14));actions.setBackground(Color.WHITE);actions.setBorder(new MatteBorder(1,0,0,0,Theme.LINE));
        JButton cancel=Theme.secondary("Cancelar"),save=Theme.primary(original==null?"Crear registro":"Guardar cambios");actions.add(cancel);actions.add(save);all.add(actions,BorderLayout.SOUTH);
        cancel.addActionListener(e->modal.dispose());
        save.addActionListener(e->{
            Map<String,String> values=new LinkedHashMap<>();
            for(var efield:fields.entrySet()){
                if(original!=null && table.pk.contains(efield.getKey()))continue;
                JComponent component=efield.getValue();String value;
                if(component instanceof JTextField j)value=j.getText().trim();
                else if(component instanceof JComboBox<?> combo){Object selected=combo.getSelectedItem();value=selected instanceof ComboValue item?item.key():"";}
                else continue;
                values.put(efield.getKey(),value);
            }
            save.setEnabled(false);
            bgWork(()->{if(original==null)repo.create(table,values);else repo.update(table,original,values);return true;},obj->{modal.dispose();info(original==null?"Registro creado correctamente.":"Cambios guardados correctamente.");renderTable();});
            // Los errores se presentan al usuario; reactivar después de que termine el trabajo.
            javax.swing.Timer timer=new javax.swing.Timer(1200,evt->save.setEnabled(true));timer.setRepeats(false);timer.start();
        });
        modal.setSize(770,Math.min(750,Math.max(510,220+((index+1)/2)*105)));
        modal.setLocationRelativeTo(this); // Centrado real respecto a la aplicación, no esquina superior.
        modal.setVisible(true);
    }
    private void saveCurrentCsv(){if(currentPage==null || currentPage.data().rows().isEmpty()){info("No hay registros para exportar.");return;}
        chooseSave("NotaIngreso_"+activeTable+".csv",path->Repo.writeCsv(path,currentPage.data()));
    }
    @FunctionalInterface private interface Writer{void write(Path path)throws Exception;}
    private void chooseSave(String suggestion,Writer writer){JFileChooser chooser=new JFileChooser();chooser.setDialogTitle(dialogTitle("Guardar exportación"));chooser.setSelectedFile(new java.io.File(suggestion));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        Path p=chooser.getSelectedFile().toPath();if(Files.exists(p)&&JOptionPane.showConfirmDialog(this,"¿Reemplazar archivo existente?",dialogTitle("Confirmar"),JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try{writer.write(p);info("Archivo guardado:\n"+p);}catch(Exception ex){error(ex);}
    }

    // =================== REPORTES SQL ===================
    private void showReports(){if(!connected){notConnected();return;}setView("reports","Reportes SQL");int token=++requestToken;reports=Reports.define(schema);
        JPanel shell=page();JPanel col=Theme.vbox(20);shell.add(col,BorderLayout.NORTH);
        JPanel intro=horizontalWith(sectionTitle("Centro de reportes","10 consultas SQL; seis con JOIN y cuatro listados. Resultados de PostgreSQL."),Theme.text("10 REPORTES",11,Theme.MUTED,true));alignLeft(intro);col.add(intro);
        JPanel toolbar=clear(new FlowLayout(FlowLayout.RIGHT,9,0));
        JButton sql=Theme.neutral("↓ Descargar las 10 consultas SQL"),csv=Theme.primary("↓ Exportar resultado CSV");
        sql.addActionListener(e->chooseSave("NotaIngreso_10_consultas.sql",p->Files.writeString(p,Reports.exportScript(reports),StandardCharsets.UTF_8)));
        csv.addActionListener(e->{if(chosenReportData!=null)chooseSave("NotaIngreso_"+chosenReport.id()+".csv",p->Repo.writeCsv(p,chosenReportData));else info("Selecciona un reporte primero.");});toolbar.add(sql);toolbar.add(csv);alignLeft(toolbar);col.add(toolbar);
        JPanel grid=clear(new GridLayout(5,2,13,12));
        for(Reports.Report report:reports){
            Theme.RoundPanel r=new Theme.RoundPanel(Color.WHITE,15);r.setLayout(new BorderLayout(12,0));r.setBorder(new EmptyBorder(14,17,14,17));
            Theme.RoundPanel id=new Theme.RoundPanel(new Color(252,234,238),10);id.setPreferredSize(new Dimension(48,42));id.setLayout(new GridBagLayout());id.add(Theme.text(report.id(),12,Theme.RED,true));r.add(id,BorderLayout.WEST);
            JPanel desc=clear(new GridLayout(2,1,0,4));desc.add(Theme.text(report.title(),12,Theme.INK,true));desc.add(Theme.text(report.join()?"SQL JOIN"+(report.inferred()?" · relación inferida":""):"Consulta de catálogo",10,report.join()?Theme.RED:Theme.MUTED,false));r.add(desc,BorderLayout.CENTER);
            r.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));r.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){loadReport(report,token);}});grid.add(r);
        }
        col.add(grid);col.add(space(9));
        JPanel resultBox=card();resultBox.setLayout(new BorderLayout(10,15));resultBox.setBorder(new EmptyBorder(19,19,17,19));
        JPanel reportHead=clear(new BorderLayout());JLabel title=Theme.text("Selecciona un reporte",17,Theme.INK,true);reportHead.add(title,BorderLayout.WEST);
        JButton viewSql=Theme.neutral("Ver consulta SQL");viewSql.addActionListener(e->{if(chosenReport!=null)showSqlDialog(chosenReport);});reportHead.add(viewSql,BorderLayout.EAST);resultBox.add(reportHead,BorderLayout.NORTH);
        JTable resultTable=new JTable();Theme.styleTable(resultTable);JScrollPane s=Theme.scroll(resultTable);s.setPreferredSize(new Dimension(750,265));resultBox.add(s,BorderLayout.CENTER);
        JLabel reportFoot=Theme.text("Consulta en tiempo real · selecciona R01 a R10",11,Theme.MUTED,false);resultBox.add(reportFoot,BorderLayout.SOUTH);col.add(resultBox);showPage(shell);
        chosenReport=null;chosenReportData=null;
        // Mantener referencias de controles para actualizar el reporte sin recrear toda la pantalla.
        reportViewerTitle=title;reportViewerTable=resultTable;reportViewerFoot=reportFoot;
        if(!reports.isEmpty())loadReport(reports.get(0),token);
    }
    private JLabel reportViewerTitle,reportViewerFoot;private JTable reportViewerTable;
    private void loadReport(Reports.Report item,int token){if(!item.available()){info("No está disponible esta relación en la base de datos.");return;}
        chosenReport=item;reportViewerTitle.setText(item.id()+" · "+item.title());reportViewerFoot.setText("Consultando PostgreSQL...");
        bgWork(()->repo.query(item.sql(),List.of()),obj->{if(token!=requestToken || !activeView.equals("reports"))return;
            Repo.Data data=(Repo.Data)obj;chosenReportData=data;
            reportViewerTable.setModel(tableModel(data));Theme.styleTable(reportViewerTable);
            for(int j=0;j<data.columns().size();j++)reportViewerTable.getColumnModel().getColumn(j).setPreferredWidth(175);
            reportViewerFoot.setText(number(data.rows().size())+" filas · "+(item.join()?"Consulta JOIN":"Listado SQL")+(item.inferred()?" · relación inferida (verificar)":""));
        });
    }
    private static DefaultTableModel tableModel(Repo.Data data){DefaultTableModel tm=new DefaultTableModel(data.columns().toArray(),0){public boolean isCellEditable(int r,int c){return false;}};
        for(Map<String,Object> row:data.rows())tm.addRow(data.columns().stream().map(k->pretty(row.get(k))).toArray());return tm;}
    private void showSqlDialog(Reports.Report report){JTextArea area=new JTextArea(report.sql()+";");area.setFont(new Font("Consolas",Font.PLAIN,13));area.setEditable(false);area.setBorder(new EmptyBorder(15,15,15,15));
        JDialog dialog=new JDialog(this,dialogTitle("Consulta "+report.id()+" · PostgreSQL"),Dialog.ModalityType.APPLICATION_MODAL);dialog.add(Theme.scroll(area));dialog.setSize(750,390);dialog.setLocationRelativeTo(this);dialog.setVisible(true);}

    // =================== AUDITORÍA Y PROCEDIMIENTOS ===================
    private void showAudit(){if(!connected){notConnected();return;}setView("audit","Auditoría y procedimientos");int token=++requestToken;
        JPanel shell=page();JPanel col=Theme.vbox(20);shell.add(col,BorderLayout.NORTH);
        JPanel intro=horizontalWith(sectionTitle("Auditoría y procedimientos almacenados","Historial real de INSERT, UPDATE y DELETE de PostgreSQL."),Theme.text("GDI 2026",11,Theme.MUTED,true));alignLeft(intro);col.add(intro);
        JLabel flag=Theme.text("Comprobando instalación de auditoría...",12,Theme.MUTED,false);alignLeft(flag);col.add(flag);
        Theme.RoundPanel forms=new Theme.RoundPanel(Color.WHITE,17);forms.setLayout(new BorderLayout(12,12));forms.setBorder(new EmptyBorder(22,25,20,25));forms.add(Theme.text("Registrar revisión GDI",18,Theme.INK,true),BorderLayout.NORTH);
        JPanel inputBlock=clear(new BorderLayout(0,9));JTextArea detail=new JTextArea(4,40);detail.setLineWrap(true);detail.setWrapStyleWord(true);detail.setFont(Theme.font(13,false));detail.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.LINE),new EmptyBorder(13,13,13,13)));
        inputBlock.add(Theme.scroll(detail),BorderLayout.CENTER);JButton send=Theme.primary("Registrar con procedimiento almacenado");send.addActionListener(e->{String txt=detail.getText().trim();bgWork(()->{repo.review(txt);return true;},v->{detail.setText("");info("Revisión registrada en PostgreSQL mediante CALL.");showAudit();});});
        inputBlock.add(wrap(send,10,0,0,0),BorderLayout.SOUTH);forms.add(inputBlock,BorderLayout.CENTER);forms.setMaximumSize(new Dimension(Short.MAX_VALUE,245));col.add(forms);
        JPanel head=horizontalWith(Theme.text("Últimos eventos de auditoría",17,Theme.INK,true),Theme.neutral("↻ Actualizar"));JButton button=(JButton)((JPanel)head).getComponent(1);button.addActionListener(e->showAudit());alignLeft(head);col.add(head);
        JTable auditTable=new JTable();Theme.styleTable(auditTable);JPanel box=card();box.setLayout(new BorderLayout());JScrollPane view=Theme.scroll(auditTable);view.setPreferredSize(new Dimension(800,245));box.add(view);col.add(box);
        JLabel foot=Theme.text("Los triggers registran movimientos desde su instalación; no los anteriores.",11,Theme.MUTED,false);col.add(foot);showPage(shell);
        bgWork(()->{
            boolean installed=repo.auditInstalled(),review=repo.reviewInstalled();Repo.Data logs=installed?repo.auditLog():new Repo.Data(List.of(),List.of(),0);
            return new Object[]{installed,review,logs};
        },data->{if(token!=requestToken || !activeView.equals("audit"))return;
            Object[] vals=(Object[])data;boolean installed=(boolean)vals[0],review=(boolean)vals[1];Repo.Data rows=(Repo.Data)vals[2];
            flag.setText(installed?"✓ Auditoría instalada  ·  Procedimiento "+(review?"disponible":"no disponible")+"  ·  "+rows.rows().size()+" eventos recientes":"Auditoría no instalada: revisar sql/01_auditoria_y_procedimientos_OPCIONAL.sql");
            flag.setForeground(installed?Theme.GREEN:Theme.RED);send.setEnabled(review);
            auditTable.setModel(tableModel(rows));Theme.styleTable(auditTable);for(int i=0;i<rows.columns().size();i++)auditTable.getColumnModel().getColumn(i).setPreferredWidth(180);
        });
    }

    // =================== ESTADO DEL SISTEMA ===================
    private void showStatus(){setView("status","Estado del sistema");if(!connected){notConnected();return;}
        JPanel shell=page();JPanel col=Theme.vbox(18);shell.add(col,BorderLayout.NORTH);
        col.add(sectionTitle("Diagnóstico del aplicativo","Conexión, estructura real de datos y requisitos técnicos."));col.add(space(10));
        JPanel facts=clear(new GridLayout(1,4,14,0));
        for(String[] f:new String[][]{{"Motor","PostgreSQL JDBC"},{"Tablas",String.valueOf(schema.count())+" / 9"},{"Módulos CRUD",String.valueOf(schema.all().stream().filter(Schema.Table::editable).count())},{"Consultas JOIN",String.valueOf(Reports.define(schema).stream().filter(r->r.join()&&r.available()).count())}}){
            JPanel c=card();c.setLayout(new GridLayout(2,1,0,8));c.setBorder(new EmptyBorder(20,20,20,20));c.add(Theme.text(f[0],12,Theme.MUTED,false));c.add(Theme.text(f[1],18,Theme.INK,true));facts.add(c);
        }col.add(facts);col.add(space(20));
        JTable list=new JTable();Theme.styleTable(list);DefaultTableModel model=new DefaultTableModel(new String[]{"Tabla","Columnas","Clave primaria","Relaciones FK","CRUD"},0){public boolean isCellEditable(int a,int b){return false;}};
        for(Schema.Table t:schema.all())model.addRow(new Object[]{t.label,t.cols.size(),String.join(", ",t.pk),t.fks.size(),t.editable()?"Habilitado":"Solo lectura"});list.setModel(model);Theme.styleTable(list);
        for(int i=0;i<5;i++)list.getColumnModel().getColumn(i).setPreferredWidth(i==2?210:180);
        col.add(Theme.text("Metadatos detectados en public",17,Theme.INK,true));JScrollPane scroll=Theme.scroll(list);scroll.setPreferredSize(new Dimension(900,430));col.add(scroll);
        col.add(Theme.text("El estado de estructura no reemplaza las pruebas de inserción, edición, eliminación y reportes con datos reales.",11,Theme.MUTED,false));showPage(shell);
    }

    // La conexión automática reutiliza el mismo DbConfig, Schema y Repo que el modo manual.
    private LocalDatabase localDatabase;
    private void startLocalDatabase(){
        JDialog progress=new JDialog(this,dialogTitle("Preparando base local"),Dialog.ModalityType.APPLICATION_MODAL);
        progress.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JPanel p=new JPanel(new BorderLayout(12,12));p.setBorder(new EmptyBorder(22,24,22,24));
        p.add(Theme.text("Preparando PostgreSQL local y comprobando los datos…",14,Theme.INK,true),BorderLayout.NORTH);
        JProgressBar bar=new JProgressBar();bar.setIndeterminate(true);p.add(bar,BorderLayout.CENTER);
        progress.setContentPane(p);progress.pack();progress.setLocationRelativeTo(this);
        new SwingWorker<Schema,Void>(){
            protected Schema doInBackground()throws Exception{
                if(localDatabase==null){localDatabase=LocalDatabase.start();LocalDatabase db=localDatabase;Runtime.getRuntime().addShutdownHook(new Thread(db::close,"detener-postgresql-local"));}
                localDatabase.apply(config);
                try(Connection c=config.connect()){Schema s=new Schema(c);if(s.count()!=9)throw new SQLException("La base local no contiene las nueve tablas.");return s;}
            }
            protected void done(){progress.dispose();try{schema=get();repo=new Repo(config);status(true);showDashboard();}catch(Exception e){status(false);Throwable cause=e.getCause()==null?e:e.getCause();error(cause);showConnectionDialog();}}
        }.execute();progress.setVisible(true);
    }

    // =================== CONEXIÓN Y SEGURIDAD ===================
    private void showConnectionDialog(){
        JDialog d=new JDialog(this,dialogTitle("Conectar a PostgreSQL"),Dialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root=new JPanel(new BorderLayout());root.setBackground(Theme.BG);d.setContentPane(root);
        JPanel head=new JPanel(new BorderLayout());head.setBackground(Color.WHITE);head.setBorder(new EmptyBorder(20,24,19,24));
        JPanel title=clear(new GridLayout(3,1,0,4));title.add(Theme.text("NOTA DE INGRESO A ALMACÉN · GDI 2026",10,Theme.RED,true));title.add(Theme.text("Conexión a PostgreSQL",21,Theme.INK,true));title.add(Theme.text("Servidor local o remoto · conexión directa JDBC, sin localhost web",11,Theme.MUTED,false));head.add(title);root.add(head,BorderLayout.NORTH);
        JPanel form=new JPanel(new GridBagLayout());form.setOpaque(false);form.setBorder(new EmptyBorder(22,24,13,24));
        JTextField host=Theme.field(),port=Theme.field(),dbname=Theme.field(),user=Theme.field();JPasswordField pass=new JPasswordField();pass.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(215,225,238)),new EmptyBorder(11,12,11,12)));pass.setFont(Theme.font(13,false));
        JComboBox<String> ssl=new JComboBox<>(new String[]{"prefer","disable","require","verify-ca","verify-full"});ssl.setFont(Theme.font(13,false));
        host.setText(config.host);port.setText(Integer.toString(config.port));dbname.setText(config.database);user.setText(config.user);ssl.setSelectedItem(config.sslMode);
        JComponent[] components={host,port,dbname,user,pass,ssl};String[] names={"Servidor / IP","Puerto","Nombre de la base de datos","Usuario PostgreSQL","Contraseña (no se almacena)","Modo SSL"};
        for(int i=0;i<components.length;i++){
            JPanel block=Theme.vbox(6);JLabel caption=Theme.text(names[i],12,Theme.INK,true);caption.setAlignmentX(Component.LEFT_ALIGNMENT);block.add(caption);block.add(space(6));
            components[i].setPreferredSize(new Dimension(250,40));components[i].setAlignmentX(Component.LEFT_ALIGNMENT);block.add(components[i]);
            GridBagConstraints gc=new GridBagConstraints();gc.gridx=i%2;gc.gridy=i/2;gc.weightx=1;gc.fill=GridBagConstraints.HORIZONTAL;gc.insets=new Insets(0,0,19,13);form.add(block,gc);
        }
        root.add(form,BorderLayout.CENTER);
        JPanel bottom=new JPanel(new BorderLayout());bottom.setBackground(Color.WHITE);bottom.setBorder(new EmptyBorder(14,23,16,24));
        JLabel hint=Theme.text("La clave manual solo se mantiene en memoria mientras la app está abierta.",10,Theme.MUTED,false);bottom.add(hint,BorderLayout.NORTH);
        JPanel buttons=clear(new FlowLayout(FlowLayout.RIGHT,9,12));JButton close=Theme.secondary("Cancelar"),save=Theme.primary("Conectar a PostgreSQL");if(LocalDatabase.available()){JButton local=Theme.secondary("Usar BD local");local.addActionListener(e->{d.dispose();startLocalDatabase();});buttons.add(local);}buttons.add(close);buttons.add(save);bottom.add(buttons,BorderLayout.SOUTH);root.add(bottom,BorderLayout.SOUTH);
        close.addActionListener(e->d.dispose());
        save.addActionListener(e->{
            try{
                connected=false;status(false);config.host=host.getText().trim();config.port=Integer.parseInt(port.getText().trim());config.database=dbname.getText().trim();config.user=user.getText().trim();config.sslMode=Objects.toString(ssl.getSelectedItem(),"prefer");
                char[] secret=pass.getPassword();config.setPassword(secret);Arrays.fill(secret,'\0');pass.setText("");
                save.setEnabled(false);save.setText("Conectando...");
                bgWork(()->{try(Connection c=config.connect()){
                    Schema s=new Schema(c);if(s.count()!=9)throw new SQLException("Se encontraron "+s.count()+" tablas; se esperaban las 9 del proyecto GDI.");return s;
                }},result->{schema=(Schema)result;repo=new Repo(config);connected=true;status(true);try{config.save();}catch(IOException ignored){}d.dispose();showDashboard();});
                javax.swing.Timer timeout=new javax.swing.Timer(2800,evt->{save.setEnabled(true);save.setText("Conectar a PostgreSQL");});timeout.setRepeats(false);timeout.start();
            }catch(NumberFormatException ex){error(new SQLException("El puerto debe ser un número entre 1 y 65535."));}
        });
        d.setSize(680,535);d.setLocationRelativeTo(this);d.setVisible(true);
    }
}
