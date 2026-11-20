package vn.techstore.service;

import vn.techstore.model.Models.*;
import vn.techstore.util.Formats;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public final class Exports {

    private Exports() {
    }
    /** Spreadsheet formula prefixes are escaped even when a user added leading whitespace. */

    public static String csvCell(Object value) {
        String s=value==null?"":value.toString();
        if(value instanceof CharSequence && s.stripLeading().matches("(?s)^[=+@-].*"))s="'"+s;
        return '"'+s.replace("\"","\"\"")+'"';
    }

    public static void csv(Path destination,List<String> header,List<List<Object>> rows) {
        try {
            Path parent=destination.toAbsolutePath().getParent();
            Path temp=Files.createTempFile(parent,"techstore-",".csv");
            try {
                try(var out=Files.newBufferedWriter(temp,StandardCharsets.UTF_8)) {
                    out.write('\uFEFF');
                    writeRow(out,header);
                    for(var row:rows)writeRow(out,row);
                }
                try {
                    Files.move(temp,destination,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                } catch(AtomicMoveNotSupportedException ex) {
                    Files.move(temp,destination,StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch(IOException ex) {
            throw new StoreException("Không xuất được CSV. Đóng tệp đang mở và kiểm tra quyền ghi thư mục.",ex);
        }
    }

    private static void writeRow(Writer out,List<?> row)throws IOException {
        for(int i=0;i<row.size();i++) {
            if(i>0)out.write(',');
            out.write(csvCell(row.get(i)));
        }
        out.write("\r\n");
    }

    public static String html(String s) {
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
    }

    public static String receipt(Snapshot s,Invoice invoice) {
        Customer customer=s.customer(invoice.customerId());
        var h=new StringBuilder("<html><head><style>body{font-family:Arial,sans-serif;font-size:12px;color:#172b32;margin:28px}h1{font-size:24px}table{width:100%;border-collapse:collapse}td,th{padding:9px;border-bottom:1px solid #dddddd;text-align:left}th{background:#f1f4f5}.right{text-align:right}</style></head><body>");
        h.append("<h1>TechStore</h1><h2>HÓA ĐƠN BÁN HÀNG ").append(Formats.invoice(invoice.id())).append("</h2>") .append("<p>Ngày lập: ").append(Formats.date(invoice.createdAt())).append("<br>Khách hàng: ").append(html(customer.name())) .append("<br>Điện thoại: ").append(html(customer.phone().isBlank()?"Không cung cấp":customer.phone())).append("</p>") .append("<table><tr><th>Sản phẩm</th><th>SL</th><th>Đơn giá</th><th>Thành tiền</th></tr>");
        for(var l:s.invoiceLines(invoice.id()))h.append("<tr><td>").append(html(s.product(l.sku()).name())).append("<br>").append(html(l.sku())) .append("</td><td>").append(l.quantity()).append("</td><td>").append(Formats.money(l.unitPrice())).append("</td><td>").append(Formats.money(l.total())).append("</td></tr>");
        h.append("</table><h2 class='right'>Tổng cộng: ").append(Formats.money(s.invoiceTotal(invoice.id()))).append("</h2>");
        if(!invoice.note().isBlank())h.append("<p>Ghi chú: ").append(html(invoice.note())).append("</p>");
        return h.append("<p>Cảm ơn quý khách.<br>Chứng từ bán hàng nội bộ, không phải hóa đơn điện tử.</p></body></html>").toString();
    }
}
