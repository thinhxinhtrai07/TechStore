package vn.techstore.data;

import vn.techstore.model.Models.*;
import vn.techstore.service.StoreException;
import vn.techstore.service.Validation;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.CRC32;

/** Versioned demo data; never deserializes Java objects from disk. */
final class SnapshotCodec {

    private static final int MAGIC = 0x54535452;

    private SnapshotCodec() {
    }
    static Snapshot read(Path path) throws IOException {
        if (Files.size(path) > 16 * 1024 * 1024) throw new IOException("Tệp dữ liệu vượt giới hạn 16 MB.");
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length < 16) throw new IOException("Tệp dữ liệu bị thiếu.");
        var crc = new CRC32();
        crc.update(bytes,0,bytes.length-8);
        if (crc.getValue() != ByteBuffer.wrap(bytes,bytes.length-8,8).getLong()) throw new IOException("Mã kiểm tra dữ liệu không khớp.");
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes,0,bytes.length-8))) {
            if (in.readInt() != MAGIC || in.readInt() != 1) throw new IOException("Định dạng dữ liệu không được hỗ trợ.");
            var categories = new ArrayList<Category>();
            var products = new ArrayList<Product>();
            var customers = new ArrayList<Customer>();
            var invoices = new ArrayList<Invoice>();
            var lines = new ArrayList<InvoiceLine>();
            for (int i=0,n=count(in);i<n;i++) categories.add(new Category(in.readInt(),in.readUTF(),in.readUTF()));
            for (int i=0,n=count(in);i<n;i++) products.add(new Product(in.readUTF(),in.readInt(),in.readUTF(),in.readUTF(),new BigDecimal(in.readUTF()),in.readInt(),in.readInt(),in.readBoolean()));
            for (int i=0,n=count(in);i<n;i++) customers.add(new Customer(in.readInt(),in.readUTF(),in.readUTF(),in.readUTF(),LocalDateTime.parse(in.readUTF())));
            for (int i=0,n=count(in);i<n;i++) invoices.add(new Invoice(in.readInt(),in.readInt(),LocalDateTime.parse(in.readUTF()),in.readUTF()));
            for (int i=0,n=count(in);i<n;i++) lines.add(new InvoiceLine(in.readInt(),in.readUTF(),in.readInt(),new BigDecimal(in.readUTF())));
            if (in.available()!=0) throw new IOException("Tệp chứa dữ liệu dư không hợp lệ.");
            var result = new Snapshot(categories,products,customers,invoices,lines);
            verify(result);
            return result;
        } catch (RuntimeException ex) {
            throw new IOException("Dữ liệu lưu không hợp lệ.",ex);
        }
    }
    static void write(Path path, Snapshot s) throws IOException {
        verify(s);
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeInt(MAGIC);
            out.writeInt(1);
            out.writeInt(s.categories().size());
            for (var c:s.categories()) {
                out.writeInt(c.id());
                out.writeUTF(c.name());
                out.writeUTF(c.description());
            }
            out.writeInt(s.products().size());
            for (var p:s.products()) {
                out.writeUTF(p.sku());
                out.writeInt(p.categoryId());
                out.writeUTF(p.name());
                out.writeUTF(p.unit());
                out.writeUTF(p.price().toPlainString());
                out.writeInt(p.stock());
                out.writeInt(p.warrantyMonths());
                out.writeBoolean(p.active());
            }
            out.writeInt(s.customers().size());
            for (var c:s.customers()) {
                out.writeInt(c.id());
                out.writeUTF(c.name());
                out.writeUTF(c.phone());
                out.writeUTF(c.address());
                out.writeUTF(c.createdAt().toString());
            }
            out.writeInt(s.invoices().size());
            for (var h:s.invoices()) {
                out.writeInt(h.id());
                out.writeInt(h.customerId());
                out.writeUTF(h.createdAt().toString());
                out.writeUTF(h.note());
            }
            out.writeInt(s.lines().size());
            for (var l:s.lines()) {
                out.writeInt(l.invoiceId());
                out.writeUTF(l.sku());
                out.writeInt(l.quantity());
                out.writeUTF(l.unitPrice().toPlainString());
            }
            out.flush();
            var crc = new CRC32();
            crc.update(buffer.toByteArray());
            out.writeLong(crc.getValue());
        }
        Path temp = Files.createTempFile(path.getParent(),"techstore-",".tmp");
        try {
            try (var file = new FileOutputStream(temp.toFile())) {
                file.write(buffer.toByteArray());
                file.getFD().sync();
            }
            try {
                Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static int count(DataInputStream in) throws IOException {
        int n=in.readInt();
        if(n<0||n>100000)throw new IOException("Số bản ghi không hợp lệ.");
        return n;
    }

    private static void verify(Snapshot s) {
        var cat=new HashSet<Integer>();
        var names=new HashSet<String>();
        var sku=new HashSet<String>();
        var customers=new HashSet<Integer>();
        var invoices=new HashSet<Integer>();
        var keys=new HashSet<String>();
        for(var c:s.categories()) {
            Validation.category(c);
            Validation.require(c.id()>0&&cat.add(c.id())&&names.add(c.name().toLowerCase(Locale.ROOT)),"Trùng mã hoặc tên loại.");
        }
        for(var p:s.products()) {
            Validation.product(p);
            Validation.require(sku.add(p.sku())&&cat.contains(p.categoryId()),"Sai liên kết sản phẩm.");
        }
        for(var c:s.customers()) {
            Validation.customer(c);
            Validation.require(c.id()>0&&customers.add(c.id()),"Trùng mã khách hàng.");
        }
        for(var h:s.invoices()) {
            Validation.text(h.note(),"Ghi chú",255,false);
            Validation.require(h.id()>0&&invoices.add(h.id())&&customers.contains(h.customerId()),"Sai liên kết hóa đơn.");
        }
        for(var l:s.lines()) {
            Validation.price(l.unitPrice());
            Validation.require(l.quantity()>0&&invoices.contains(l.invoiceId())&&sku.contains(l.sku())&&keys.add(l.invoiceId()+":"+l.sku()),"Sai chi tiết hóa đơn.");
        }
        for(var h:s.invoices())Validation.require(s.lines().stream().anyMatch(l->l.invoiceId()==h.id()),"Hóa đơn không có dòng hàng.");
    }
}
