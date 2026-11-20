package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.List;

final class SalePanel extends JPanel {

    private final AppFrame app;

    private final JTable catalog=Theme.table("Mã SP","Sản phẩm","Giá bán","Còn");

    private final JTable cart=Theme.table("Sản phẩm","SL","Đơn giá","Thành tiền");

    private final JTextField search=Theme.field("",20),note;

    private final JLabel total=Theme.label("0 ₫",27,true),cartHint=Theme.muted(" ");

    private final JComboBox<Customer> customer;

    private final JButton pay;

    private List<Product> visible=List.of();
    SalePanel(AppFrame app) {
        super(new BorderLayout());
        setOpaque(false);
        this.app=app;
        note=Theme.field(app.cartNote(),18);
        add(AppFrame.heading("Bán hàng","Chọn sản phẩm, kiểm tra giỏ hàng và lưu hóa đơn thanh toán ngay."),BorderLayout.NORTH);
        var left=Theme.panel(new BorderLayout(0,10));
        left.add(Theme.toolbar(Theme.label("Tìm sản phẩm",13,false),search),BorderLayout.NORTH);
        catalog.getColumnModel().getColumn(1).setPreferredWidth(230);
        catalog.getColumnModel().getColumn(2).setPreferredWidth(120);
        catalog.getColumnModel().getColumn(0).setMaxWidth(85);
        catalog.getColumnModel().getColumn(3).setMaxWidth(55);
        left.add(Theme.scroll(catalog));
        var quantity=new JSpinner(new SpinnerNumberModel(1,1,Integer.MAX_VALUE,1));
        quantity.setPreferredSize(new Dimension(74,36));
        var add=Theme.button("Thêm vào giỏ",true,()->addSelected(quantity));
        var addBar=Theme.toolbar(Theme.label("Số lượng",13,false),quantity,add);
        addBar.setBorder(new EmptyBorder(12,0,0,0));
        left.add(addBar,BorderLayout.SOUTH);
        var right=Theme.panel(new BorderLayout(0,12));
        right.setBorder(new EmptyBorder(0,15,0,0));
        var details=Theme.vertical();
        customer=new JComboBox<>(app.snapshot().customers().toArray(Customer[]::new));
        customer.setPreferredSize(new Dimension(285,37));
        app.snapshot().customers().stream().filter(c->app.cartCustomer()>0?c.id()==app.cartCustomer():c.name().equals("Khách lẻ")).findFirst().ifPresent(customer::setSelectedItem);
        if(customer.getSelectedItem() instanceof Customer c)app.cartCustomer(c.id());
        customer.addActionListener(e-> {
            if(customer.getSelectedItem() instanceof Customer c)app.cartCustomer(c.id());
        });
        details.add(Theme.muted("Khách hàng"));
        details.add(Box.createVerticalStrut(5));
        var customerRow=Theme.panel(new BorderLayout(8,0));
        customerRow.add(customer);
        customerRow.add(Theme.button("Thêm khách",false,()->Forms.customer(app,null)),BorderLayout.EAST);
        details.add(customerRow);
        right.add(details,BorderLayout.NORTH);
        cart.setRowHeight(45);
        cart.getColumnModel().getColumn(0).setPreferredWidth(180);
        cart.getColumnModel().getColumn(1).setPreferredWidth(35);
        cart.getColumnModel().getColumn(1).setMaxWidth(45);
        cart.getColumnModel().getColumn(2).setPreferredWidth(100);
        cart.getColumnModel().getColumn(3).setPreferredWidth(110);
        var basket=Theme.panel(new BorderLayout());
        basket.add(Theme.scroll(cart));
        var actions=Theme.toolbar(Theme.button("Sửa số lượng",false,this::changeQuantity),Theme.button("Bỏ dòng",false,this::remove));
        actions.setBorder(new EmptyBorder(9,0,0,0));
        basket.add(actions,BorderLayout.SOUTH);
        right.add(basket);
        var summary=Theme.vertical();
        summary.add(Theme.muted("Ghi chú hóa đơn"));
        summary.add(Box.createVerticalStrut(5));
        summary.add(note);
        Theme.onChange(note,()->app.cartNote(note.getText()));
        summary.add(Box.createVerticalStrut(12));
        var amountRow=Theme.panel(new BorderLayout());
        amountRow.add(Theme.label("Tổng thanh toán",14,true));
        amountRow.add(total,BorderLayout.EAST);
        summary.add(amountRow);
        summary.add(Box.createVerticalStrut(5));
        summary.add(cartHint);
        summary.add(Box.createVerticalStrut(14));
        pay=Theme.button("Thanh toán",true,this::checkout);
        pay.setAlignmentX(Component.LEFT_ALIGNMENT);
        var paymentRow=Theme.panel(new GridLayout(1,2,8,0));
        paymentRow.add(pay);
        paymentRow.add(Theme.button("Xóa giỏ hàng",false,()-> {
            if(!app.cart().isEmpty()&&app.confirm("Bỏ toàn bộ sản phẩm trong giỏ hàng?")) {
                app.cart().clear();
                refreshCart();
            }
        }));
        summary.add(paymentRow);
        right.add(summary,BorderLayout.SOUTH);
        var split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,left,right);
        split.setOpaque(false);
        split.setBorder(null);
        split.setDividerSize(10);
        split.setResizeWeight(.51);
        split.setDividerLocation(520);
        split.setContinuousLayout(true);
        left.setMinimumSize(new Dimension(350,300));
        right.setMinimumSize(new Dimension(405,300));
        add(split);
        Theme.onChange(search,this::filter);
        Theme.doubleClick(catalog,()->addSelected(quantity));
        Theme.doubleClick(cart,this::changeQuantity);
        filter();
        refreshCart();
    }

    private void filter() {
        String text=Formats.fold(search.getText().strip());
        visible=app.snapshot().products().stream().filter(p->p.active()&&p.stock()>0).filter(p->Formats.fold(p.sku()+" "+p.name()).contains(text)).toList();
        Theme.rows(catalog,visible.stream().map(p->new Object[] {
            p.sku(),p.name(),p.price(),p.stock()
        }).toList());
    }

    private void addSelected(JSpinner quantity) {
        if(catalog.getSelectedRow()<0) {
            app.info("Chọn một sản phẩm trong danh sách trước.");
            return;
        }
        try {
            quantity.commitEdit();
            var p=visible.get(catalog.convertRowIndexToModel(catalog.getSelectedRow()));
            int qty=((Number)quantity.getValue()).intValue();
            var old=app.cart().get(p.sku());
            long next=(long)qty+(old==null?0:old.quantity());
            Validation.require(next>0&&next<=p.stock(),"Số lượng trong giỏ vượt tồn kho của "+p.name()+".");
            Validation.require(old==null||old.expectedPrice().compareTo(p.price())==0,"Giá sản phẩm trong giỏ đã cũ. Bỏ dòng rồi thêm lại.");
            app.cart().put(p.sku(),new CartLine(p.sku(),(int)next,p.price()));
            refreshCart();
        } catch(java.text.ParseException ex) {
            Theme.error(app,new StoreException("Số lượng phải là số nguyên dương."));
        } catch(RuntimeException ex) {
            Theme.error(app,ex);
        }
    }

    private String selectedSku() {
        if(cart.getSelectedRow()<0)return null;
        return new ArrayList<>(app.cart().keySet()).get(cart.convertRowIndexToModel(cart.getSelectedRow()));
    }

    private void remove() {
        var sku=selectedSku();
        if(sku!=null) {
            app.cart().remove(sku);
            refreshCart();
        }
    }

    private void changeQuantity() {
        var sku=selectedSku();
        if(sku==null)return;
        var old=app.cart().get(sku);
        String text=JOptionPane.showInputDialog(app,"Số lượng mới",String.valueOf(old.quantity()));
        if(text==null)return;
        try {
            int qty=Integer.parseInt(text.strip());
            var product=app.snapshot().product(sku);
            Validation.require(qty>0&&qty<=product.stock(),"Số lượng phải lớn hơn 0 và không vượt tồn kho.");
            app.cart().put(sku,new CartLine(sku,qty,old.expectedPrice()));
            refreshCart();
        } catch(NumberFormatException ex) {
            Theme.error(app,new StoreException("Số lượng phải là số nguyên dương."));
        } catch(RuntimeException ex) {
            Theme.error(app,ex);
        }
    }

    private void refreshCart() {
        var rows=new ArrayList<Object[]>();
        BigDecimal amount=BigDecimal.ZERO;
        long quantity=0;
        for(var line:app.cart().values()) {
            String name=app.snapshot().products().stream().filter(p->p.sku().equals(line.sku())).map(Product::name).findFirst().orElse(line.sku()+" (không còn tồn tại)");
            rows.add(new Object[] {
                name,line.quantity(),line.expectedPrice(),line.total()
            });
            amount=amount.add(line.total());
            quantity+=line.quantity();
        }
        Theme.rows(cart,rows);
        total.setText(Formats.money(amount));
        cartHint.setText(app.cart().isEmpty()?"Chưa có sản phẩm trong giỏ.":app.cart().size()+" mặt hàng · "+quantity+" sản phẩm");
        pay.setEnabled(!app.cart().isEmpty()&&customer.getItemCount()>0);
    }

    private void checkout() {
        try {
            Customer c=(Customer)customer.getSelectedItem();
            Validation.require(c!=null,"Hãy thêm và chọn khách hàng.");
            var sale=new Sale(c.id(),note.getText().strip(),new ArrayList<>(app.cart().values()));
            Validation.sale(sale);
            if(app.confirm("Xác nhận đã nhận "+Formats.money(sale.total())+" và lưu hóa đơn cho "+c.name()+"?"))app.checkout(sale);
        } catch(RuntimeException ex) {
            Theme.error(app,ex);
        }
    }
}
