package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.util.Formats;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.List;

final class OverviewPanel extends JPanel {
    OverviewPanel(AppFrame app) {
        super(new BorderLayout(0,20));
        setOpaque(false);
        var s=app.snapshot();
        var today=LocalDate.now();
        var top=Theme.vertical();
        top.add(AppFrame.heading("Tổng quan cửa hàng","Tình hình bán hàng ngày "+today.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))+"."));
        var invoices=s.invoices().stream().filter(h->h.createdAt().toLocalDate().equals(today)).toList();
        BigDecimal revenue=invoices.stream().map(h->s.invoiceTotal(h.id())).reduce(BigDecimal.ZERO,BigDecimal::add);
        var metrics=Theme.panel(new GridLayout(1,3,16,0));
        metrics.add(metric("DOANH THU HÔM NAY",Formats.money(revenue),"Hóa đơn đã thanh toán"));
        metrics.add(metric("HÓA ĐƠN HÔM NAY",Formats.number(invoices.size()),"Thanh toán ngay tại cửa hàng"));
        long stock=s.products().stream().mapToLong(Product::stock).sum();
        metrics.add(metric("TỔNG TỒN KHO",Formats.number(stock),s.products().size()+" mặt hàng trong danh mục"));
        top.add(metrics);
        add(top,BorderLayout.NORTH);
        var middle=Theme.panel(new BorderLayout(0,18));
        var chartBox=Theme.panel(new BorderLayout(0,10));
        chartBox.add(Theme.label("Doanh thu 7 ngày gần nhất",16,true),BorderLayout.NORTH);
        var chart=new RevenueChart(s,today);
        chart.setPreferredSize(new Dimension(700,115));
        chartBox.add(chart);
        middle.add(Theme.surface(chartBox),BorderLayout.NORTH);
        var tables=Theme.panel(new GridLayout(1,2,18,0));
        var recent=Theme.panel(new BorderLayout(0,12));
        recent.add(Theme.label("Hóa đơn gần đây",16,true),BorderLayout.NORTH);
        var orders=s.invoices().stream().sorted(Comparator.comparing(Invoice::createdAt).thenComparingInt(Invoice::id).reversed()).limit(8).toList();
        var table=Theme.table("Hóa đơn","Khách hàng","Tổng tiền");
        table.getColumnModel().getColumn(0).setMaxWidth(110);
        table.getColumnModel().getColumn(2).setPreferredWidth(145);
        Theme.rows(table,orders.stream().map(h->new Object[] {
            Formats.invoice(h.id()),s.customer(h.customerId()).name(),s.invoiceTotal(h.id())
        }).toList());
        Theme.doubleClick(table,()-> {
            if(table.getSelectedRow()>=0)app.invoice(orders.get(table.convertRowIndexToModel(table.getSelectedRow())).id());
        });
        recent.add(Theme.scroll(table));
        tables.add(recent);
        var low=Theme.panel(new BorderLayout(0,12));
        low.add(Theme.label("Hàng cần theo dõi tồn",16,true),BorderLayout.NORTH);
        var lowTable=Theme.table("Mã SP","Sản phẩm","Còn");
        lowTable.getColumnModel().getColumn(0).setMaxWidth(90);
        lowTable.getColumnModel().getColumn(2).setMaxWidth(60);
        var products=s.products().stream().filter(p->p.active()&&p.stock()<=10).sorted(Comparator.comparingInt(Product::stock)).toList();
        Theme.rows(lowTable,products.stream().map(p->new Object[] {
            p.sku(),p.name(),p.stock()
        }).toList());
        lowTable.getColumnModel().getColumn(1).setPreferredWidth(230);
        low.add(Theme.scroll(lowTable));
        low.add(Theme.muted(products.isEmpty()?"Không có sản phẩm đang bán tồn từ 10 trở xuống.":"Các sản phẩm đang bán có tồn kho từ 10 trở xuống."),BorderLayout.SOUTH);
        tables.add(low);
        middle.add(tables);
        add(middle);
        var actions=Theme.toolbar(Theme.button("Lập hóa đơn mới",true,()->app.navigate("sale")),Theme.button("Xem báo cáo",false,()->app.navigate("reports")));
        actions.setBorder(null);
        add(actions,BorderLayout.SOUTH);
    }

    private JComponent metric(String caption,String amount,String description) {
        var p=Theme.vertical();
        p.add(Theme.muted(caption));
        p.add(Box.createVerticalStrut(10));
        p.add(Theme.label(amount,26,true));
        p.add(Box.createVerticalStrut(6));
        p.add(Theme.muted(description));
        return Theme.surface(p);
    }

    private static final class RevenueChart extends JComponent {
        private final List<BigDecimal> values=new ArrayList<>();
        private final List<String> labels=new ArrayList<>();
        RevenueChart(Snapshot s,LocalDate today) {
            for(int i=6;i>=0;i--) {
                var date=today.minusDays(i);
                labels.add(date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")));
                values.add(s.invoices().stream().filter(h->h.createdAt().toLocalDate().equals(date)).map(h->s.invoiceTotal(h.id())).reduce(BigDecimal.ZERO,BigDecimal::add));
            }
        }
        @Override protected void paintComponent(Graphics graphics) {
            var g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int top=28,bottom=getHeight()-28,height=bottom-top;
            double max=values.stream().mapToDouble(BigDecimal::doubleValue).max().orElse(0);
            if(max==0)max=1;
            g.setFont(Theme.FONT.deriveFont(11f));
            int left=10,width=getWidth()-20,slot=width/7;
            g.setColor(Theme.LINE);
            g.drawLine(left,bottom,getWidth()-10,bottom);
            for(int i=0;i<7;i++) {
                int x=left+slot*i+slot/4;
                int barWidth=Math.max(12,slot/2);
                int barHeight=(int)(values.get(i).doubleValue()/max*(height-9));
                g.setColor(Theme.ACCENT);
                if(barHeight>0)g.fillRoundRect(x,bottom-barHeight,barWidth,barHeight,5,5);
                g.setColor(Theme.MUTED);
                String money=Formats.number(values.get(i));
                int textWidth=g.getFontMetrics().stringWidth(money);
                g.drawString(money,x+(barWidth-textWidth)/2,Math.max(16,bottom-barHeight-7));
                String label=labels.get(i);
                g.drawString(label,x+(barWidth-g.getFontMetrics().stringWidth(label))/2,bottom+18);
            }
            g.dispose();
        }
    }
}
