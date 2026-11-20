package vn.techstore.ui;

import vn.techstore.service.StoreException;
import java.time.*;
import java.time.format.*;

record DateRange(LocalDate from,LocalDate to) {
    static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    static DateRange parse(String from,String to) {
        try {
            var start=from.isBlank()?null:LocalDate.parse(from.strip(),FORMAT);
            var end=to.isBlank()?null:LocalDate.parse(to.strip(),FORMAT);
            if(start!=null&&end!=null&&start.isAfter(end))throw new StoreException("Ngày bắt đầu phải nhỏ hơn hoặc bằng ngày kết thúc.");
            return new DateRange(start,end);
        } catch(DateTimeParseException ex) {
            throw new StoreException("Ngày không hợp lệ. Nhập theo dạng dd/MM/yyyy, ví dụ 20/11/2026.");
        }
    }
    boolean contains(LocalDateTime date) {
        var d=date.toLocalDate();
        return (from==null||!d.isBefore(from))&&(to==null||!d.isAfter(to));
    }
}
