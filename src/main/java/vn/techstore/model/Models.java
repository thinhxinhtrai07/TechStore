package vn.techstore.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/** Immutable values shared by the UI, services and persistence implementations. */
public final class Models {

    private Models() {
    }

    public record Category(int id, String name, String description) {
        @Override public String toString() {
            return name;
        }
    }

    public record Product(String sku, int categoryId, String name, String unit, BigDecimal price, int stock, int warrantyMonths, boolean active) {
        public Product {
            price = money(price);
        }
        public Product withStock(int value) {
            return new Product(sku, categoryId, name, unit, price, value, warrantyMonths, active);
        }
        @Override public String toString() {
            return sku + " · " + name;
        }
    }

    public record Customer(int id, String name, String phone, String address, LocalDateTime createdAt) {
        @Override public String toString() {
            return name + (phone.isBlank() ? "" : " · " + phone);
        }
    }

    public record Invoice(int id, int customerId, LocalDateTime createdAt, String note) {
    }

    public record InvoiceLine(int invoiceId, String sku, int quantity, BigDecimal unitPrice) {
        public InvoiceLine {
            unitPrice = money(unitPrice);
        }
        public BigDecimal total() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    public record CartLine(String sku, int quantity, BigDecimal expectedPrice) {
        public CartLine {
            expectedPrice = money(expectedPrice);
        }
        public BigDecimal total() {
            return expectedPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    public record Sale(int customerId, String note, List<CartLine> lines) {
        public Sale {
            lines = List.copyOf(lines);
        }
        public BigDecimal total() {
            return lines.stream().map(CartLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    public record Snapshot(List<Category> categories, List<Product> products, List<Customer> customers, List<Invoice> invoices, List<InvoiceLine> lines) {
        public Snapshot {
            categories = List.copyOf(categories);
            products = List.copyOf(products);
            customers = List.copyOf(customers);
            invoices = List.copyOf(invoices);
            lines = List.copyOf(lines);
        }
        public Category category(int id) {
            return categories.stream().filter(c -> c.id() == id).findFirst().orElseThrow();
        }
        public Customer customer(int id) {
            return customers.stream().filter(c -> c.id() == id).findFirst().orElseThrow();
        }
        public Product product(String sku) {
            return products.stream().filter(p -> p.sku().equals(sku)).findFirst().orElseThrow();
        }
        public List<InvoiceLine> invoiceLines(int id) {
            return lines.stream().filter(l -> l.invoiceId() == id).toList();
        }
        public BigDecimal invoiceTotal(int id) {
            return invoiceLines(id).stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    public static BigDecimal money(BigDecimal value) {
        if (value == null) throw new IllegalArgumentException("Giá tiền không được để trống.");
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}
