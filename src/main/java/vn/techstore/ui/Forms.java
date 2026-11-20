package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.text.ParseException;
import java.time.LocalDateTime;

final class Forms {

    private Forms() {
    }
    static void product(AppFrame app,Product old) {
        if(app.snapshot().categories().isEmpty()) {
            Theme.error(app,new StoreException("Thêm loại sản phẩm trước khi tạo sản phẩm."));
            return;
        }
        var form=new Form(app,old==null?"Thêm sản phẩm":"Sửa sản phẩm");
        var sku=Theme.field(old==null?"":old.sku(),22);
        sku.setEditable(old==null);
        var name=Theme.field(old==null?"":old.name(),22);
        var category=new JComboBox<>(app.snapshot().categories().toArray(Category[]::new));
        if(old!=null)category.setSelectedItem(app.snapshot().category(old.categoryId()));
        var unit=Theme.field(old==null?"Cái":old.unit(),22);
        var price=Theme.field(old==null?"0":old.price().stripTrailingZeros().toPlainString(),22);
        var stock=new JSpinner(new SpinnerNumberModel(old==null?0:old.stock(),0,Integer.MAX_VALUE,1));
        var warranty=new JSpinner(new SpinnerNumberModel(old==null?12:old.warrantyMonths(),0,120,1));
        var active=new JCheckBox("Đang kinh doanh",old==null||old.active());
        active.setOpaque(false);
        form.add("Mã sản phẩm *",sku);
        form.add("Tên sản phẩm *",name);
        form.add("Loại sản phẩm *",category);
        form.add("Đơn vị tính *",unit);
        form.add("Giá bán (đồng) *",price);
        form.add("Số lượng tồn *",stock);
        form.add("Bảo hành (tháng)",warranty);
        form.add("Trạng thái",active);
        form.note("Giá nhập bằng chữ số, ví dụ 150000. Mã sản phẩm được giữ cố định sau khi tạo.");
        form.onSave(()-> {
            var value=new Product(sku.getText().strip().toUpperCase(java.util.Locale.ROOT),((Category)category.getSelectedItem()).id(), name.getText().strip(),unit.getText().strip(),Formats.parseMoney(price.getText()),integer(stock),integer(warranty),active.isSelected());
            Validation.product(value);
            return ()->app.store().saveProduct(value,old);
        });
        form.open();
    }
    static void category(AppFrame app,Category old) {
        var form=new Form(app,old==null?"Thêm loại sản phẩm":"Sửa loại sản phẩm");
        var name=Theme.field(old==null?"":old.name(),24);
        var description=Theme.field(old==null?"":old.description(),24);
        form.add("Tên loại *",name);
        form.add("Mô tả",description);
        form.note("Tên loại không được trùng với loại đã có.");
        form.onSave(()-> {
            var value=new Category(old==null?0:old.id(),name.getText().strip(),description.getText().strip());
            Validation.category(value);
            return ()->app.store().saveCategory(value);
        });
        form.open();
    }
    static void customer(AppFrame app,Customer old) {
        var form=new Form(app,old==null?"Thêm khách hàng":"Sửa khách hàng");
        var name=Theme.field(old==null?"":old.name(),25);
        var phone=Theme.field(old==null?"":old.phone(),25);
        var address=Theme.field(old==null?"":old.address(),25);
        form.add("Tên khách hàng *",name);
        form.add("Số điện thoại",phone);
        form.add("Địa chỉ",address);
        form.note("Có thể để trống số điện thoại. Nếu nhập, dùng 10–11 chữ số.");
        form.onSave(()-> {
            var value=new Customer(old==null?0:old.id(),name.getText().strip(),phone.getText().strip(),address.getText().strip(),old==null?LocalDateTime.now():old.createdAt());
            Validation.customer(value);
            return ()->app.store().saveCustomer(value);
        });
        form.open();
    }

    private static int integer(JSpinner spinner) {
        try {
            spinner.commitEdit();
            return ((Number)spinner.getValue()).intValue();
        } catch(ParseException ex) {
            throw new StoreException("Hãy nhập một số nguyên hợp lệ.");
        }
    }

    private static final class Form extends JDialog {
        private final AppFrame app;
        private final JPanel fields=new JPanel(new GridBagLayout());
        private final JPanel body=Theme.vertical();
        private int row;
        private java.util.function.Supplier<Runnable> save;
        Form(AppFrame app,String title) {
            super(app,title,true);
            this.app=app;
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            var root=new JPanel(new BorderLayout(0,18));
            root.setBorder(new EmptyBorder(24,26,22,26));
            root.add(Theme.label(title,22,true),BorderLayout.NORTH);
            fields.setOpaque(false);
            body.add(fields);
            root.add(body);
            var buttons=Theme.toolbar(Theme.button("Hủy",false,this::dispose),Theme.button("Lưu thay đổi",true,this::submit));
            ((FlowLayout)buttons.getLayout()).setAlignment(FlowLayout.RIGHT);
            buttons.setBorder(null);
            root.add(buttons,BorderLayout.SOUTH);
            setContentPane(root);
            getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        void add(String label,JComponent component) {
            var c=new GridBagConstraints();
            c.gridx=0;
            c.gridy=row;
            c.anchor=GridBagConstraints.WEST;
            c.insets=new Insets(6,0,6,18);
            fields.add(Theme.label(label,13,false),c);
            c.gridx=1;
            c.weightx=1;
            c.fill=GridBagConstraints.HORIZONTAL;
            c.insets=new Insets(6,0,6,0);
            component.setPreferredSize(new Dimension(320,38));
            fields.add(component,c);
            row++;
        }
        void note(String text) {
            body.add(Box.createVerticalStrut(14));
            var l=Theme.muted("<html><body style='width:380px'>"+text+"</body></html>");
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(l);
        }
        void onSave(java.util.function.Supplier<Runnable> save) {
            this.save=save;
        }
        void submit() {
            try {
                Runnable operation=save.get();
                UiTask.run(this,"Đang lưu dữ liệu",()-> {
                    operation.run();
                    return true;
                },ok-> {
                    dispose();
                    app.refresh(null);
                });
            } catch(RuntimeException ex) {
                Theme.error(this,ex);
            }
        }
        void open() {
            pack();
            setMinimumSize(new Dimension(590,getHeight()));
            setLocationRelativeTo(app);
            setVisible(true);
        }
    }
}
