package com.notaingreso;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;

/** Interfaz nativa personalizada, sin frameworks externos. */
public final class Theme {
    private Theme(){}
    public static final Color NAVY=new Color(9,21,38),NAVY2=new Color(15,32,54),RED=new Color(219,24,43),RED_DARK=new Color(183,14,34),BG=new Color(245,247,251),INK=new Color(21,39,61),MUTED=new Color(111,130,154),LINE=new Color(228,234,243),GREEN=new Color(19,157,113),WHITE=Color.WHITE;
    public static Font font(int sz, boolean bold){return new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,sz);}
    public static JLabel text(String s,int size,Color color,boolean bold){JLabel l=new JLabel(s);l.setFont(font(size,bold));l.setForeground(color);return l;}
    public static JPanel vbox(int gap){JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
    public static JPanel hbox(int gap){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,gap,0));p.setOpaque(false);return p;}
    public static void pad(JComponent c,int t,int l,int b,int r){c.setBorder(new EmptyBorder(t,l,b,r));}
    public static Color blend(Color a,Color b,float t){return new Color((int)(a.getRed()*(1-t)+b.getRed()*t),(int)(a.getGreen()*(1-t)+b.getGreen()*t),(int)(a.getBlue()*(1-t)+b.getBlue()*t));}
    public static class RoundPanel extends JPanel {
        public int radius;public Color base;public boolean shadow=false;
        public RoundPanel(Color color,int radius){this.radius=radius;this.base=color;setOpaque(false);}
        @Override protected void paintComponent(Graphics g){Graphics2D gg=(Graphics2D)g.create();gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            if(shadow){gg.setColor(new Color(16,40,65,12));gg.fillRoundRect(2,4,getWidth()-4,getHeight()-5,radius,radius);}
            gg.setColor(base);gg.fillRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);
            if(base.equals(Color.WHITE)){gg.setColor(LINE);gg.drawRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);}
            gg.dispose();super.paintComponent(g);}
    }
    public static class Button extends JButton {
        private Color base,fore;private boolean hover;
        private int rad=12;
        public Button(String text, Color background,Color foreground){super(text);base=background;fore=foreground;setFont(font(13,true));setForeground(fore);setBorder(new EmptyBorder(11,18,11,18));setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter(){public void mouseEntered(MouseEvent e){hover=true;repaint();}public void mouseExited(MouseEvent e){hover=false;repaint();}});
        }
        public void setBase(Color c){base=c;repaint();}
        @Override protected void paintComponent(Graphics g){Graphics2D gg=(Graphics2D)g.create();gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Color c=hover?blend(base,base.equals(WHITE)?new Color(233,237,244):Color.BLACK,.07f):base;
            gg.setColor(c);gg.fillRoundRect(0,0,getWidth(),getHeight(),rad,rad);
            if(base.equals(WHITE)){gg.setColor(LINE);gg.drawRoundRect(0,0,getWidth()-1,getHeight()-1,rad,rad);}
            gg.dispose();super.paintComponent(g);}
    }
    public static JButton primary(String s){return new Button(s,RED,WHITE);}
    public static JButton neutral(String s){return new Button(s,WHITE,INK);}
    public static JButton secondary(String s){return new Button(s,new Color(239,243,249),INK);}
    /** Vectores simples: no dependen de fuentes emoji ni de recursos externos. */
    public static class Symbol implements Icon{
        private final String name;private final int size;private final Color col;
        public Symbol(String n,int size,Color color){this.name=n;this.size=size;this.col=color;}
        public int getIconWidth(){return size;}public int getIconHeight(){return size;}
        @Override public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D d=(Graphics2D)g.create();d.translate(x,y);d.scale(size/24.0,size/24.0);d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);d.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));d.setColor(col);
            switch(name){
                case "dashboard"->{d.drawRoundRect(3,3,7,7,2,2);d.drawRoundRect(14,3,7,7,2,2);d.drawRoundRect(3,14,7,7,2,2);d.drawRoundRect(14,14,7,7,2,2);}
                case "producto"->{d.drawRect(5,8,14,12);d.drawLine(5,8,12,3);d.drawLine(19,8,12,3);d.drawLine(12,3,12,8);d.drawLine(12,8,12,20);}
                case "proveedor"->{d.drawRoundRect(3,8,18,13,2,2);d.drawLine(7,8,7,3);d.drawLine(7,3,17,3);d.drawLine(17,3,17,8);d.drawLine(3,13,21,13);}
                case "factura"->{d.drawRoundRect(6,3,13,18,1,1);d.drawLine(9,8,16,8);d.drawLine(9,12,16,12);d.drawLine(9,16,14,16);}
                case "guia"->{d.drawRoundRect(2,8,14,10,2,2);d.drawLine(16,11,20,11);d.drawLine(20,11,22,15);d.drawLine(22,15,22,18);d.drawOval(5,16,3,3);d.drawOval(17,16,3,3);}
                case "detalle"->{d.drawRoundRect(5,3,14,18,2,2);for(int k=0;k<3;k++){d.drawLine(8,8+k*4,16,8+k*4);d.drawLine(7,8+k*4,7,8+k*4);}}
                case "reportes"->{d.drawLine(4,20,20,20);d.drawRect(5,11,3,9);d.drawRect(11,6,3,14);d.drawRect(17,3,3,17);}
                case "auditoria"->{d.drawOval(4,4,16,16);d.drawLine(12,7,12,12);d.drawLine(12,12,16,14);}
                case "ajustes"->{d.drawOval(7,7,10,10);d.drawOval(11,11,2,2);d.drawLine(12,2,12,6);d.drawLine(12,18,12,22);d.drawLine(2,12,6,12);d.drawLine(18,12,22,12);}
                case "encargado"->{d.drawOval(8,3,8,8);d.drawArc(4,13,16,12,0,180);}
                case "transporte"->{d.drawRect(3,8,18,10);d.drawOval(5,16,4,4);d.drawOval(15,16,4,4);d.drawLine(10,8,10,18);}
                case "observacion"->{d.drawRoundRect(4,4,16,15,3,3);d.drawLine(8,9,16,9);d.drawLine(8,13,14,13);d.drawLine(9,19,7,22);}
                default->{d.drawOval(4,4,16,16);d.drawLine(8,12,16,12);}
            }d.dispose();}
    }
    public static JTextField field(){JTextField t=new JTextField();t.setFont(font(13,false));t.setForeground(INK);t.setBackground(WHITE);t.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(215,225,238)),new EmptyBorder(11,12,11,12)));return t;}
    public static void styleTable(JTable table){table.setFont(font(12,false));table.setRowHeight(42);table.setShowGrid(false);table.setFillsViewportHeight(true);table.setSelectionBackground(new Color(234,240,250));table.setSelectionForeground(INK);table.setForeground(INK);table.setBackground(WHITE);table.getTableHeader().setPreferredSize(new Dimension(200,43));table.getTableHeader().setFont(font(11,true));table.getTableHeader().setBackground(new Color(248,250,253));table.getTableHeader().setForeground(MUTED);table.getTableHeader().setReorderingAllowed(false);table.setIntercellSpacing(new Dimension(0,0));table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);}
    public static JScrollPane scroll(Component c){JScrollPane s=new JScrollPane(c);s.setBorder(BorderFactory.createEmptyBorder());s.getViewport().setBackground(BG);s.getVerticalScrollBar().setUnitIncrement(18);return s;}
}
