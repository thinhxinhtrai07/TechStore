package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.List;

final class ReportPanel extends JPanel {

    private final AppFrame app;

    private final JTextField from=Theme.field(LocalDate.now().minusDays(29).format(DateRange.FORMAT),10),to=Theme.field(LocalDate.now().format(DateRange.FORMAT),10);

    private final JLabel revenue=Theme.label("",25,true),orders=Theme.label("",25,true),units=Theme.label("",25,true);

    private final JTable daily=Theme.table("Ngày","Số hóa đơn","Sản phẩm đã bán","Doanh thu"),products=Theme.table("Mã SP","Sản phẩm","Số lượng","Doanh thu");

    private final JTabbedPane tabs=new JTabbedPane();

    private List<List<Object>> dailyRows=List.of(),productRows=List.of();
    ReportPanel(AppFrame app) {
        super(new BorderLayout(0,20));
        this.app=app;
        setOpaque(false);
        var top=Theme.vertical();
        top.add(AppFrame.heading("Báo cáo bán hàng","Doanh thu ghi nhận từ hóa đơn đã thanh toán. Đơn vị tiền tệ VND."));
        top.add(Theme.toolbar(Theme.label("Từ ngày",13,false),from,Theme.label("Đến ngày",13,false),to,Theme.button("Xem báo cáo",true,this::calculate),Theme.button("Xuất CSV",false,this::export),Theme.muted("dd/MM/yyyy")));
        var metrics=Theme.panel(new GridLayout(1,3,15,0));
        metrics.add(metric("DOANH THU",revenue));
        metrics.add(metric("SỐ HÓA ĐƠN",orders));
        metrics.add(metric("SẢN PHẨM ĐÃ BÁN",units));
        top.add(metrics);
        add(top,BorderLayout.NORTH);
        tabs.addTab("Doanh thu theo ngày",Theme.scroll(daily));
        tabs.addTab("Sản phẩm đã bán",Theme.scroll(products));
        add(tabs);
        add(Theme.muted("Báo cáo phản ánh tiền bán hàng, chưa tính giá vốn hoặc lợi nhuận."),BorderLayout.SOUTH);
        calculate();
    }

    private JComponent metric(String caption,JLabel value) {
        var p=Theme.vertical();
        p.add(Theme.muted(caption));
        p.add(Box.createVerticalStrut(10));
        p.add(value);
        return Theme.surface(p);
    }

    private void calculate() {
        try {
            var range=DateRange.parse(from.getText(),to.getText());
            var s=app.snapshot();
            var invoices=s.invoices().stream().filter(h->range.contains(h.createdAt())).toList();
            var ids=new HashSet<Integer>();
            for(var h:invoices)ids.add(h.id());
            var lines=s.lines().stream().filter(l->ids.contains(l.invoiceId())).toList();
            BigDecimal total=lines.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO,BigDecimal::add);
            revenue.setText(Formats.money(total));
            orders.setText(Formats.number(invoices.size()));
            units.setText(Formats.number(lines.stream().mapToLong(InvoiceLine::quantity).sum()));
            var dates=new TreeSet<LocalDate>();
            for(var h:invoices)dates.add(h.createdAt().toLocalDate());
            var rows=new ArrayList<List<Object>>();
            for(var date:dates) {
                var dayInvoices=invoices.stream().filter(h->h.createdAt().toLocalDate().equals(date)).toList();
                long count=dayInvoices.stream().flatMap(h->s.invoiceLines(h.id()).stream()).mapToLong(InvoiceLine::quantity).sum();
                BigDecimal amount=dayInvoices.stream().map(h->s.invoiceTotal(h.id())).reduce(BigDecimal.ZERO,BigDecimal::add);
                rows.add(List.of(date,dayInvoices.size(),count,amount));
            }
            dailyRows=List.copyOf(rows);
            Theme.rows(daily,dailyRows.stream().map(List::toArray).toList());
            var skus=new TreeSet<String>();
            for(var l:lines)skus.add(l.sku());
            rows=new ArrayList<>();
            for(var sku:skus) {
                var matches=lines.stream().filter(l->l.sku().equals(sku)).toList();
                rows.add(List.of(sku,s.product(sku).name(),matches.stream().mapToLong(InvoiceLine::quantity).sum(),matches.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO,BigDecimal::add)));
            }
            rows.sort((a,b)->((BigDecimal)b.get(3)).compareTo((BigDecimal)a.get(3)));
            productRows=List.copyOf(rows);
            Theme.rows(products,productRows.stream().map(List::toArray).toList());
        } catch(RuntimeException ex) {
            Theme.error(app,ex);
        }
    }

    private void export() {
        boolean byDay=tabs.getSelectedIndex()==0;
        app.export(byDay?"doanh-thu-theo-ngay.csv":"san-pham-da-ban.csv",byDay?List.of("Ngày","Số hóa đơn","Sản phẩm đã bán","Doanh thu VND"):List.of("Mã SP","Sản phẩm","Số lượng","Doanh thu VND"),byDay?dailyRows:productRows);
    }
}
