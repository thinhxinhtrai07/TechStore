package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

final class InvoicePanel extends JPanel {

    private final AppFrame app;

    private final JTable table=Theme.table("Hóa đơn","Ngày lập","Khách hàng","Số lượng","Tổng tiền","Ghi chú");

    private final JTextField search=Theme.field("",22),from=Theme.field("",9),to=Theme.field("",9);

    private final JLabel count=Theme.muted(" ");

    private DateRange range=new DateRange(null,null);

    private List<Invoice> visible=List.of();
    InvoicePanel(AppFrame app) {
        super(new BorderLayout());
        this.app=app;
        setOpaque(false);
        var top=Theme.vertical();
        top.add(AppFrame.heading("Hóa đơn","Tra cứu hóa đơn đã lưu, xem chứng từ và in lại khi cần."));
        top.add(Theme.toolbar(Theme.label("Tìm mã / khách",13,false),search,Theme.button("Xem chi tiết",true,this::detail),Theme.button("Xuất CSV",false,this::export)));
        top.add(Theme.toolbar(Theme.label("Từ ngày",13,false),from,Theme.label("Đến ngày",13,false),to,Theme.button("Lọc",false,this::apply),Theme.button("Tất cả",false,()-> {
            from.setText("");
            to.setText("");
            search.setText("");
            apply();
        }),Theme.muted("dd/MM/yyyy")));
        add(top,BorderLayout.NORTH);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(2).setPreferredWidth(190);
        table.getColumnModel().getColumn(4).setPreferredWidth(125);
        table.getColumnModel().getColumn(5).setPreferredWidth(170);
        add(Theme.scroll(table));
        count.setBorder(new javax.swing.border.EmptyBorder(12,0,0,0));
        add(count,BorderLayout.SOUTH);
        Theme.onChange(search,this::filter);
        Theme.doubleClick(table,this::detail);
        filter();
    }

    private void apply() {
        try {
            range=DateRange.parse(from.getText(),to.getText());
            filter();
        } catch(RuntimeException ex) {
            Theme.error(app,ex);
        }
    }

    private void filter() {
        String text=Formats.fold(search.getText().strip());
        var s=app.snapshot();
        visible=s.invoices().stream().filter(h->range.contains(h.createdAt())).filter(h->Formats.fold(Formats.invoice(h.id())+" "+h.id()+" "+s.customer(h.customerId()).name()+" "+s.customer(h.customerId()).phone()).contains(text)).sorted(Comparator.comparing(Invoice::createdAt).thenComparingInt(Invoice::id).reversed()).toList();
        Theme.rows(table,visible.stream().map(h->new Object[] {
            Formats.invoice(h.id()),h.createdAt(),s.customer(h.customerId()).name(),s.invoiceLines(h.id()).stream().mapToLong(InvoiceLine::quantity).sum(),s.invoiceTotal(h.id()),h.note()
        }).toList());
        var amount=visible.stream().map(h->s.invoiceTotal(h.id())).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add);
        count.setText(visible.size()+" hóa đơn  ·  Tổng giá trị "+Formats.money(amount));
    }

    private void detail() {
        if(table.getSelectedRow()<0) {
            app.info("Chọn một hóa đơn để xem chi tiết.");
            return;
        }
        app.invoice(visible.get(table.convertRowIndexToModel(table.getSelectedRow())).id());
    }

    private void export() {
        var rows=new ArrayList<List<Object>>();
        var s=app.snapshot();
        for(var h:visible)rows.add(List.of(Formats.invoice(h.id()),Formats.date(h.createdAt()),s.customer(h.customerId()).name(),s.invoiceTotal(h.id()),h.note()));
        app.export("hoa-don.csv",List.of("Hóa đơn","Ngày lập","Khách hàng","Tổng tiền VND","Ghi chú"),rows);
    }
}
