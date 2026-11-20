package vn.techstore.ui;

import vn.techstore.data.Store;
import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

public final class AppFrame extends JFrame {

    private final Store store;

    private Snapshot snapshot;

    private final JPanel pageHost=new JPanel(new BorderLayout());

    private final JLabel status=Theme.muted(" ");

    private final Map<String,JButton> navigation=new LinkedHashMap<>();

    private String current="overview";

    private final LinkedHashMap<String,CartLine> cart=new LinkedHashMap<>();

    private int cartCustomer;

    private String cartNote="";

    public AppFrame(Store store,Snapshot snapshot) {
        super("TechStore — Quản lý cửa hàng phụ kiện máy tính");
        this.store=store;
        this.snapshot=snapshot;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        Rectangle available=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width=Math.min(1360,available.width-24),height=Math.min(850,available.height-24);
        setMinimumSize(new Dimension(Math.min(1120,width),Math.min(720,height)));
        setSize(width,height);
        setLocationRelativeTo(null);
        var root=new JPanel(new BorderLayout());
        root.add(sidebar(),BorderLayout.WEST);
        var workspace=new JPanel(new BorderLayout());
        var top=new JPanel(new BorderLayout());
        top.setBackground(Theme.WHITE);
        top.setBorder(new EmptyBorder(15,26,15,26));
        top.add(Theme.label("CỬA HÀNG PHỤ KIỆN MÁY TÍNH",12,true),BorderLayout.WEST);
        var right=Theme.panel(new FlowLayout(FlowLayout.RIGHT,14,0));
        right.add(Theme.muted(store.description()));
        right.add(Theme.button("Làm mới  F5",false,()->refresh(null)));
        top.add(right,BorderLayout.EAST);
        workspace.add(top,BorderLayout.NORTH);
        pageHost.setBorder(new EmptyBorder(24,26,16,26));
        workspace.add(pageHost);
        status.setBorder(new EmptyBorder(0,27,12,20));
        workspace.add(status,BorderLayout.SOUTH);
        root.add(workspace);
        setContentPane(root);
        navigate(current);
        getRootPane().registerKeyboardAction(e->refresh(null),KeyStroke.getKeyStroke("F5"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e->navigate("sale"),KeyStroke.getKeyStroke(KeyEvent.VK_N,InputEvent.CTRL_DOWN_MASK),JComponent.WHEN_IN_FOCUSED_WINDOW);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if(cart.isEmpty()||confirm("Giỏ hàng chưa thanh toán sẽ được bỏ. Bạn muốn đóng phần mềm?")) {
                    store.close();
                    dispose();
                }
            }
        });
    }
    Store store() {
        return store;
    }

    public Snapshot snapshot() {
        return snapshot;
    }
    LinkedHashMap<String,CartLine> cart() {
        return cart;
    }
    int cartCustomer() {
        return cartCustomer;
    }
    void cartCustomer(int value) {
        cartCustomer=value;
    }
    String cartNote() {
        return cartNote;
    }
    void cartNote(String value) {
        cartNote=value;
    }

    private JComponent sidebar() {
        var side=new JPanel(new BorderLayout());
        side.setBackground(Theme.NAV);
        side.setPreferredSize(new Dimension(214,100));
        var stack=Theme.vertical();
        stack.setBorder(new EmptyBorder(30,18,0,18));
        var name=Theme.label("TechStore",26,true);
        name.setForeground(Color.WHITE);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        stack.add(name);
        var sub=Theme.label("Quản lý bán hàng",12,false);
        sub.setForeground(new Color(163,183,191));
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        stack.add(Box.createVerticalStrut(5));
        stack.add(sub);
        stack.add(Box.createVerticalStrut(36));
        addNav(stack,"overview","Tổng quan");
        addNav(stack,"sale","Bán hàng");
        stack.add(Box.createVerticalStrut(22));
        var cap=Theme.label("DANH MỤC",10,true);
        cap.setForeground(new Color(139,163,173));
        cap.setBorder(new EmptyBorder(0,12,10,0));
        stack.add(cap);
        addNav(stack,"products","Sản phẩm");
        addNav(stack,"categories","Loại sản phẩm");
        addNav(stack,"customers","Khách hàng");
        stack.add(Box.createVerticalStrut(22));
        addNav(stack,"invoices","Hóa đơn");
        addNav(stack,"reports","Báo cáo bán hàng");
        side.add(stack,BorderLayout.NORTH);
        var bottom=Theme.vertical();
        bottom.setBorder(new EmptyBorder(20,28,25,20));
        var version=Theme.label("TechStore 1.0",12,false);
        version.setForeground(new Color(163,183,191));
        bottom.add(version);
        var hint=Theme.label("Ctrl + N   Lập hóa đơn",11,false);
        hint.setForeground(new Color(139,163,173));
        bottom.add(Box.createVerticalStrut(7));
        bottom.add(hint);
        side.add(bottom,BorderLayout.SOUTH);
        return side;
    }

    private void addNav(JPanel stack,String key,String title) {
        var b=new JButton(title);
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setFont(Theme.FONT.deriveFont(14f));
        b.setForeground(new Color(205,218,224));
        b.setBackground(Theme.NAV);
        b.setBorder(new EmptyBorder(13,13,13,8));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFocusPainted(true);
        b.setMaximumSize(new Dimension(180,47));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e->navigate(key));
        navigation.put(key,b);
        stack.add(b);
        stack.add(Box.createVerticalStrut(3));
    }

    public void navigate(String key) {
        current=key;
        navigation.forEach((k,b)-> {
            b.setBackground(k.equals(key)?new Color(43,74,82):Theme.NAV);
            b.setForeground(k.equals(key)?Color.WHITE:new Color(205,218,224));
        });
        pageHost.removeAll();
        pageHost.add(switch(key) {
            case "products"->new CatalogPanel(this,CatalogPanel.Kind.PRODUCT);
            case "categories"->new CatalogPanel(this,CatalogPanel.Kind.CATEGORY);
            case "customers"->new CatalogPanel(this,CatalogPanel.Kind.CUSTOMER);
            case "sale"->new SalePanel(this);
            case "invoices"->new InvoicePanel(this);
            case "reports"->new ReportPanel(this);
            default->new OverviewPanel(this);
        });
        pageHost.revalidate();
        pageHost.repaint();
        status.setText(snapshot.products().size()+" sản phẩm  ·  "+snapshot.customers().size()+" khách hàng  ·  "+snapshot.invoices().size()+" hóa đơn");
    }

    public void refresh(Runnable after) {
        UiTask.run(this,"Đang tải dữ liệu",store::load,next-> {
            snapshot=next;
            navigate(current);
            if(after!=null)after.run();
        });
    }
    void mutate(String title,Runnable operation) {
        UiTask.run(this,title,()-> {
            operation.run();
            return true;
        },ok->refresh(null));
    }
    boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this,message,"Xác nhận",JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE)==JOptionPane.YES_OPTION;
    }
    void info(String message) {
        JOptionPane.showMessageDialog(this,message,"TechStore",JOptionPane.INFORMATION_MESSAGE);
    }
    void invoice(int id) {
        snapshot.invoices().stream().filter(h->h.id()==id).findFirst().ifPresent(h->new ReceiptDialog(this,snapshot,h).setVisible(true));
    }
    void checkout(Sale sale) {
        UiTask.run(this,"Đang lưu hóa đơn",()->store.checkout(sale),id-> {
            // Clear the cart as soon as the commit is acknowledged, before a potentially failing refresh.
            cart.clear();
            cartNote="";
            navigate("sale");
            info("Đã lưu hóa đơn "+Formats.invoice(id)+". Tồn kho đã được cập nhật.");
            refresh(()->invoice(id));
        });
    }
    void export(String defaultName,List<String> headers,List<List<Object>> rows) {
        var chooser=new JFileChooser();
        chooser.setDialogTitle("Xuất dữ liệu CSV");
        chooser.setSelectedFile(new java.io.File(defaultName));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        Path file=chooser.getSelectedFile().toPath();
        if(!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))file=file.resolveSibling(file.getFileName()+".csv");
        if(Files.exists(file)&&!confirm("Tệp đã tồn tại. Bạn có muốn ghi đè?"))return;
        Path destination=file;
        UiTask.run(this,"Đang xuất dữ liệu",()-> {
            Exports.csv(destination,headers,rows);
            return destination;
        },saved->info("Đã xuất tệp:\n"+saved.toAbsolutePath()));
    }
    static JComponent heading(String title,String subtitle) {
        var box=Theme.vertical();
        box.add(Theme.label(title,26,true));
        box.add(Box.createVerticalStrut(7));
        box.add(Theme.muted(subtitle));
        box.setBorder(new EmptyBorder(0,0,22,0));
        return box;
    }
}
