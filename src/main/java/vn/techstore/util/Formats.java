package vn.techstore.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import vn.techstore.service.StoreException;

public final class Formats {

    public static final Locale VI=Locale.forLanguageTag("vi-VN");

    public static final DateTimeFormatter DATE_TIME=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formats() {
    }

    public static String number(Number n) {
        return NumberFormat.getIntegerInstance(VI).format(n);
    }

    public static String money(BigDecimal n) {
        var f=NumberFormat.getNumberInstance(VI);
        f.setMaximumFractionDigits(2);
        return f.format(n)+" ₫";
    }

    public static String date(LocalDateTime d) {
        return DATE_TIME.format(d);
    }

    public static String invoice(int id) {
        return "HD"+String.format(Locale.ROOT,"%05d",id);
    }

    public static BigDecimal parseMoney(String s) {
        if(!s.strip().matches("[0-9]+([.,][0-9]{1,2})?"))throw new StoreException("Nhập giá bằng chữ số, ví dụ 150000. Không dùng dấu phân cách hàng nghìn.");
        return new BigDecimal(s.strip().replace(',','.'));
    }

    public static String fold(String s) {
        return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('đ','d').replace('Đ','D').toLowerCase(VI);
    }
}
