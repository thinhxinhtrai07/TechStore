package vn.techstore.ui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.util.function.Consumer;
import vn.techstore.util.Formats;

public final class Theme {

    public static final Color INK=new Color(30,43,50),MUTED=new Color(105,117,126),BG=new Color(244,246,247), LINE=new Color(224,229,232),ACCENT=new Color(27,107,94),NAV=new Color(24,43,51),WHITE=Color.WHITE;

    public static final Font FONT=new Font("Segoe UI",Font.PLAIN,14);

    private Theme() {
    }

    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch(Exception ignored) {
        }
        for(var key:java.util.Collections.list(UIManager.getDefaults().keys()))if(UIManager.get(key) instanceof Font)UIManager.put(key,FONT);
        UIManager.put("Panel.background",BG);
        UIManager.put("Label.foreground",INK);
        UIManager.put("TextField.background",WHITE);
        UIManager.put("TextField.foreground",INK);
        UIManager.put("TextField.caretForeground",INK);
        UIManager.put("ComboBox.background",WHITE);
        UIManager.put("ComboBox.foreground",INK);
        UIManager.put("ComboBoxUI","javax.swing.plaf.basic.BasicComboBoxUI");
        UIManager.put("ComboBox.selectionBackground",new Color(226,240,235));
        UIManager.put("ComboBox.selectionForeground",INK);
        UIManager.put("TabbedPaneUI","javax.swing.plaf.basic.BasicTabbedPaneUI");
        UIManager.put("TabbedPane.selected",WHITE);
        UIManager.put("ScrollBarUI","javax.swing.plaf.basic.BasicScrollBarUI");
        UIManager.put("ScrollBar.thumb",new Color(202,211,214));
        UIManager.put("ScrollBar.track",BG);
        UIManager.put("Table.selectionBackground",new Color(226,240,235));
        UIManager.put("Table.selectionForeground",INK);
        UIManager.put("ToolTip.background",new Color(255,255,234));
        UIManager.put("ToolTip.border",new LineBorder(LINE));
    }

    public static JLabel label(String text,int size,boolean bold) {
        var l=new JLabel(text);
        l.setFont(FONT.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        return l;
    }

    public static JLabel muted(String text) {
        var l=label(text,13,false);
        l.setForeground(MUTED);
        return l;
    }

    public static JPanel panel(LayoutManager layout) {
        var p=new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    public static JPanel vertical() {
        var p=new JPanel() {
            @Override protected void addImpl(Component c,Object constraints,int index) {
                if(c instanceof JComponent child)child.setAlignmentX(Component.LEFT_ALIGNMENT);
                super.addImpl(c,constraints,index);
            }
        };
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        return p;
    }

    public static JTextField field(String text,int columns) {
        var f=new JTextField(text,columns);
        f.setFont(FONT);
        f.setBorder(new CompoundBorder(new LineBorder(LINE),new EmptyBorder(9,10,9,10)));
        return f;
    }

    public static JButton button(String text,boolean primary,Runnable action) {
        var b=new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                var g=(Graphics2D)graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                Color base=primary?ACCENT:WHITE;
                if(getModel().isRollover())base=primary?ACCENT.darker():new Color(239,243,243);
                if(getModel().isPressed())base=base.darker();
                if(!isEnabled())base=new Color(229,233,233);
                g.setColor(base);
                g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,8,8);
                if(!primary) {
                    g.setColor(LINE);
                    g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,8,8);
                }
                if(isFocusOwner()) {
                    g.setColor(primary?new Color(120,190,170):ACCENT);
                    g.drawRoundRect(2,2,getWidth()-5,getHeight()-5,6,6);
                }
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        b.setUI(new BasicButtonUI());
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorder(new EmptyBorder(10,17,10,17));
        b.setFont(FONT.deriveFont(Font.BOLD,13));
        b.setForeground(primary?WHITE:INK);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e->action.run());
        return b;
    }

    public static JComponent surface(JComponent child) {
        var p=new JPanel(new BorderLayout());
        p.setBackground(WHITE);
        p.setBorder(new CompoundBorder(new LineBorder(LINE),new EmptyBorder(14,16,14,16)));
        p.add(child);
        return p;
    }

    public static JTable table(String... columns) {
        var model=new DefaultTableModel(columns,0) {
            @Override public boolean isCellEditable(int r,int c) {
                return false;
            }
            @Override public Class<?> getColumnClass(int c) {
                for(int r=0;r<getRowCount();r++) {
                    Object value=getValueAt(r,c);
                    if(value!=null)return value.getClass();
                }
                return Object.class;
            }
        };
        var t=new JTable(model);
        t.setRowHeight(42);
        t.setFont(FONT.deriveFont(13f));
        t.setShowVerticalLines(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(new Color(238,241,242));
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setIntercellSpacing(new Dimension(0,1));
        t.setFillsViewportHeight(true);
        t.setBackground(WHITE);
        t.setAutoCreateRowSorter(true);
        t.getTableHeader().setPreferredSize(new Dimension(100,40));
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setDefaultRenderer((table,value,selected,focus,row,col)-> {
            var l=label(String.valueOf(value),12,true);
            l.setOpaque(true);
            l.setBackground(new Color(245,247,248));
            l.setForeground(MUTED);
            l.setBorder(new EmptyBorder(0,12,0,8));
            return l;
        });
        var renderer=new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col) {
                super.getTableCellRendererComponent(table,value,selected,false,row,col);
                setBorder(new EmptyBorder(0,12,0,10));
                setBackground(selected?new Color(226,240,235):(row%2==0?WHITE:new Color(251,252,252)));
                setForeground(INK);
                setHorizontalAlignment(value instanceof Number?SwingConstants.RIGHT:SwingConstants.LEFT);
                if(value instanceof BigDecimal b)setText(Formats.money(b));
                else if(value instanceof Integer i)setText(Formats.number(i));
                else if(value instanceof java.time.LocalDateTime d)setText(Formats.date(d));
                else if(value instanceof java.time.LocalDate d)setText(d.format(DateRange.FORMAT));
                return this;
            }
        };
        t.setDefaultRenderer(Object.class,renderer);
        t.setDefaultRenderer(Number.class,renderer);
        return t;
    }

    public static JScrollPane scroll(JTable table) {
        var s=new JScrollPane(table);
        s.setColumnHeaderView(table.getTableHeader());
        s.setBorder(new LineBorder(LINE));
        s.getViewport().setBackground(WHITE);
        return s;
    }

    public static void rows(JTable table,java.util.List<Object[]> rows) {
        var m=(DefaultTableModel)table.getModel();
        m.setRowCount(0);
        for(var row:rows)m.addRow(row);
    }

    public static JPanel toolbar(JComponent... children) {
        var p=panel(new FlowLayout(FlowLayout.LEFT,8,0));
        for(var child:children)p.add(child);
        p.setBorder(new EmptyBorder(0,0,15,0));
        return p;
    }

    public static void onChange(JTextField field,Runnable action) {
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                action.run();
            }
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                action.run();
            }
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                action.run();
            }
        });
    }

    public static void doubleClick(JTable table,Runnable action) {
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if(e.getClickCount()==2&&table.getSelectedRow()>=0)action.run();
            }
        });
    }

    public static void error(Component parent,Throwable ex) {
        String message=ex.getMessage();
        JOptionPane.showMessageDialog(parent,message==null?"Không thực hiện được thao tác.":message,"Không thể thực hiện",JOptionPane.WARNING_MESSAGE);
    }
}
