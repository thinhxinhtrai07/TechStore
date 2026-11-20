package vn.techstore.service;

import vn.techstore.model.Models.*;
import java.math.BigDecimal;
import java.util.HashSet;

public final class Validation {

    private Validation() {
    }

    public static String text(String value, String label, int max, boolean required) {
        String clean = value == null ? "" : value.strip();
        require(!required || !clean.isEmpty(), label + " không được để trống.");
        require(clean.length() <= max, label + " tối đa " + max + " ký tự.");
        require(clean.codePoints().noneMatch(Character::isISOControl), label + " chứa ký tự điều khiển không hợp lệ.");
        return clean;
    }

    public static void category(Category c) {
        text(c.name(), "Tên loại", 100, true);
        text(c.description(), "Mô tả", 255, false);
    }

    public static void product(Product p) {
        require(p.sku().matches("[A-Za-z0-9_-]{1,20}"), "Mã sản phẩm gồm 1–20 chữ cái, chữ số, dấu gạch ngang hoặc gạch dưới.");
        require(p.categoryId() > 0, "Hãy chọn loại sản phẩm.");
        text(p.name(), "Tên sản phẩm", 150, true);
        text(p.unit(), "Đơn vị tính", 20, true);
        price(p.price());
        require(p.stock() >= 0, "Tồn kho không được âm.");
        require(p.warrantyMonths() >= 0 && p.warrantyMonths() <= 120, "Bảo hành phải từ 0 đến 120 tháng.");
    }

    public static void customer(Customer c) {
        text(c.name(), "Tên khách hàng", 100, true);
        text(c.address(), "Địa chỉ", 255, false);
        require(c.phone().isBlank() || c.phone().matches("[0-9]{10,11}"), "Số điện thoại phải gồm 10–11 chữ số.");
    }

    public static void price(BigDecimal p) {
        require(p != null && p.signum() >= 0 && p.compareTo(new BigDecimal("9999999999999999.99")) <= 0, "Giá tiền phải không âm và nằm trong giới hạn DECIMAL(18,2).");
    }

    public static void sale(Sale s) {
        require(s.customerId() > 0, "Hãy chọn khách hàng.");
        text(s.note(), "Ghi chú", 255, false);
        require(!s.lines().isEmpty(), "Hóa đơn cần có ít nhất một sản phẩm.");
        var seen = new HashSet<String>();
        for (CartLine line : s.lines()) {
            require(seen.add(line.sku()), "Một sản phẩm chỉ được có một dòng trong hóa đơn.");
            require(line.quantity() > 0, "Số lượng bán phải lớn hơn 0.");
            price(line.expectedPrice());
        }
    }

    public static void require(boolean condition, String message) {
        if (!condition) throw new StoreException(message);
    }
}
