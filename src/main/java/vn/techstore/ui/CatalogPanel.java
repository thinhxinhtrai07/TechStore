package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

final class CatalogPanel extends JPanel {
    enum Kind {
        PRODUCT,CATEGORY,CUSTOMER
    }

    private final AppFrame app;

    private final Kind kind;

    private final JTable table;

    private final JTextField search=Theme.field("",25);

    private final JComboBox<String> state=new JComboBox<>(new String[] {
        "Tất cả trạng thái","Đang kinh doanh","Ngừng kinh doanh","Tồn kho ≤ 10"
    });

    private final JComboBox<Object> category=new JComboBox<>();

    private final JLabel count=Theme.muted(" ");

    private List<?> visible=List.of();
    CatalogPanel(AppFrame app,Kind kind) {
        super(new BorderLayout());
        setOpaque(false);
        this.app=app;
        this.kind=kind;
        String title=switch(kind) {
            case PRODUCT->"Sản phẩm";
            case CATEGORY->"Loại sản phẩm";
            case CUSTOMER->"Khách hàng";
        };
        String subtitle=switch(kind) {
            case PRODUCT->"Theo dõi giá bán, tồn kho và trạng thái kinh doanh.";
            case CATEGORY->"Sắp xếp sản phẩm theo nhóm để tra cứu nhanh hơn.";
            case CUSTOMER->"Thông tin liên hệ và lịch sử mua hàng của khách.";
        };
        var north=Theme.vertical();
        north.add(AppFrame.heading(title,subtitle));
        var edit=Theme.button("Sửa",false,this::edit);
        var delete=Theme.button("Xóa",false,this::delete);
        edit.setEnabled(false);
        delete.setEnabled(false);
        var tools=Theme.toolbar(Theme.label("Tìm kiếm",13,false),search,Theme.button("Thêm mới",true,this::create),edit,delete,Theme.button("Xuất CSV",false,this::export));
        north.add(tools);
        if(kind==Kind.PRODUCT) {
            category.addItem("Tất cả loại hàng");
            for(var c:app.snapshot().categories())category.addItem(c);
            north.add(Theme.toolbar(category,state));
            category.addActionListener(e->filter());
            state.addActionListener(e->filter());
        }
        add(north,BorderLayout.NORTH);
        table=Theme.table(switch(kind) {
            case PRODUCT->new String[] {
                "Mã SP","Tên sản phẩm","Loại hàng","Giá bán","Tồn kho","BH tháng","Trạng thái"
            };
            case CATEGORY->new String[] {
                "Mã loại","Tên loại","Mô tả","Số mặt hàng"
            };
            case CUSTOMER->new String[] {
                "Mã KH","Tên khách hàng","Số điện thoại","Địa chỉ","Hóa đơn","Đã mua"
            };
        });
        if(kind==Kind.PRODUCT) {
            table.getColumnModel().getColumn(1).setPreferredWidth(240);
            table.getColumnModel().getColumn(3).setPreferredWidth(120);
            table.getColumnModel().getColumn(6).setPreferredWidth(130);
        }
        if(kind==Kind.CUSTOMER) {
            table.getColumnModel().getColumn(1).setPreferredWidth(170);
            table.getColumnModel().getColumn(3).setPreferredWidth(170);
        }
        table.getColumnModel().getColumn(0).setMaxWidth(kind==Kind.PRODUCT?100:85);
        if(kind==Kind.CATEGORY)table.getColumnModel().getColumn(3).setMaxWidth(140);
        if(kind==Kind.CUSTOMER)table.getColumnModel().getColumn(4).setMaxWidth(90);
        add(Theme.scroll(table));
        count.setBorder(new javax.swing.border.EmptyBorder(12,0,0,0));
        add(count,BorderLayout.SOUTH);
        table.getSelectionModel().addListSelectionListener(e-> {
            boolean selected=table.getSelectedRow()>=0;
            edit.setEnabled(selected);
            delete.setEnabled(selected);
        });
        Theme.onChange(search,this::filter);
        Theme.doubleClick(table,this::edit);
        filter();
    }

    private boolean match(String text) {
        return Formats.fold(text).contains(Formats.fold(search.getText().strip()));
    }

    private void filter() {
        if(table==null)return;
        var s=app.snapshot();
        var rows=new ArrayList<Object[]>();
        switch(kind) {
            case PRODUCT-> {
                visible=s.products().stream().filter(p->match(p.sku()+" "+p.name()+" "+s.category(p.categoryId()).name())) .filter(p->!(category.getSelectedItem() instanceof Category c)||p.categoryId()==c.id()) .filter(p->switch(state.getSelectedIndex()) {
                    case 1->p.active();
                    case 2->!p.active();
                    case 3->p.active()&&p.stock()<=10;
                    default->true;
                }).toList();
                for(var item:visible) {
                    var p=(Product)item;
                    rows.add(new Object[] {
                        p.sku(),p.name(),s.category(p.categoryId()).name(),p.price(),p.stock(),p.warrantyMonths(),p.active()?"Đang bán":"Ngừng bán"
                    });
                }
            }
            case CATEGORY-> {
                visible=s.categories().stream().filter(c->match(c.id()+" "+c.name()+" "+c.description())).toList();
                for(var item:visible) {
                    var c=(Category)item;
                    rows.add(new Object[] {
                        c.id(),c.name(),c.description(),(int)s.products().stream().filter(p->p.categoryId()==c.id()).count()
                    });
                }
            }
            case CUSTOMER-> {
                visible=s.customers().stream().filter(c->match(c.id()+" "+c.name()+" "+c.phone()+" "+c.address())).toList();
                for(var item:visible) {
                    var c=(Customer)item;
                    var invoices=s.invoices().stream().filter(h->h.customerId()==c.id()).toList();
                    var total=invoices.stream().map(h->s.invoiceTotal(h.id())).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add);
                    rows.add(new Object[] {
                        c.id(),c.name(),c.phone(),c.address(),invoices.size(),total
                    });
                }
            }
        }
        Theme.rows(table,rows);
        count.setText(visible.isEmpty()?"Không có bản ghi phù hợp. Thử đổi bộ lọc hoặc thêm bản ghi mới.":"Hiển thị "+visible.size()+" bản ghi  ·  Nhấp đúp một dòng để chỉnh sửa");
    }

    private Object selected() {
        return table.getSelectedRow()<0?null:visible.get(table.convertRowIndexToModel(table.getSelectedRow()));
    }

    private void create() {
        switch(kind) {
            case PRODUCT->Forms.product(app,null);
            case CATEGORY->Forms.category(app,null);
            case CUSTOMER->Forms.customer(app,null);
        }
    }

    private void edit() {
        Object item=selected();
        if(item==null)return;
        switch(kind) {
            case PRODUCT->Forms.product(app,(Product)item);
            case CATEGORY->Forms.category(app,(Category)item);
            case CUSTOMER->Forms.customer(app,(Customer)item);
        }
    }

    private void delete() {
        Object item=selected();
        if(item==null)return;
        String name=item instanceof Product p?p.name():item instanceof Category c?c.name():((Customer)item).name();
        if(!app.confirm("Xóa \""+name+"\"? Bản ghi đang được sử dụng sẽ được giữ lại."))return;
        app.mutate("Đang xóa bản ghi",()-> {
            switch(kind) {
                case PRODUCT->app.store().deleteProduct(((Product)item).sku());
                case CATEGORY->app.store().deleteCategory(((Category)item).id());
                case CUSTOMER->app.store().deleteCustomer(((Customer)item).id());
            }
        });
    }

    private void export() {
        var header=new ArrayList<String>();
        for(int i=0;i<table.getColumnCount();i++)header.add(table.getColumnName(i));
        var rows=new ArrayList<List<Object>>();
        for(int i=0;i<table.getRowCount();i++) {
            var row=new ArrayList<Object>();
            for(int j=0;j<table.getColumnCount();j++)row.add(table.getValueAt(i,j));
            rows.add(row);
        }
        app.export(kind.name().toLowerCase(Locale.ROOT)+".csv",header,rows);
    }
}
