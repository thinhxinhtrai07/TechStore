package vn.techstore.data;

import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import java.io.IOException;
import java.nio.channels.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

/** Local, single-process demonstration backend. SQL Server remains the main backend. */
public final class DemoStore implements Store {

    private final Path file;

    private final FileChannel channel;

    private final FileLock lock;

    private Snapshot state;

    private boolean closed;

    public DemoStore(Path file) {
        this.file=file.toAbsolutePath();
        FileChannel opened=null;
        FileLock acquired=null;
        try {
            Files.createDirectories(this.file.getParent());
            opened=FileChannel.open(this.file.resolveSibling(this.file.getFileName()+".lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            acquired=opened.tryLock();
            if(acquired==null)throw new StoreException("Dữ liệu mẫu đang được một cửa sổ khác sử dụng.");
            state=Files.exists(this.file)?SnapshotCodec.read(this.file):SampleData.create();
            if(!Files.exists(this.file))SnapshotCodec.write(this.file,state);
            channel=opened;
            lock=acquired;
        } catch(IOException|RuntimeException ex) {
            try {
                if(acquired!=null)acquired.release();
                if(opened!=null)opened.close();
            } catch(IOException ignored) {
            }
            if(ex instanceof StoreException se)throw se;
            if(ex instanceof OverlappingFileLockException)throw new StoreException("Dữ liệu mẫu đang được mở ở cửa sổ khác.");
            throw new StoreException("Không mở được dữ liệu mẫu. Hãy kiểm tra quyền ghi hoặc dùng một thư mục dữ liệu khác; tệp hiện có được giữ nguyên.",ex);
        }
    }

    @Override public synchronized Snapshot load() {
        ensureOpen();
        return state;
    }

    private void ensureOpen() {
        Validation.require(!closed,"Kho dữ liệu đã đóng.");
    }

    private void commit(Snapshot next) {
        ensureOpen();
        try {
            SnapshotCodec.write(file,next);
            state=next;
        } catch(IOException ex) {
            throw new StoreException("Không lưu được dữ liệu. Thay đổi chưa được áp dụng.",ex);
        }
    }

    private Snapshot with(List<Category> c,List<Product> p,List<Customer> k,List<Invoice> h,List<InvoiceLine> l) {
        return new Snapshot(c,p,k,h,l);
    }

    @Override public synchronized void saveCategory(Category c) {
        ensureOpen();
        Validation.category(c);
        var rows=new ArrayList<>(state.categories());
        Validation.require(rows.stream().noneMatch(x->x.id()!=c.id()&&x.name().equalsIgnoreCase(c.name())),"Tên loại sản phẩm đã tồn tại.");
        if(c.id()==0) {
            int id=rows.stream().mapToInt(Category::id).max().orElse(0)+1;
            rows.add(new Category(id,c.name(),c.description()));
        } else {
            Validation.require(rows.removeIf(x->x.id()==c.id()),"Loại sản phẩm không còn tồn tại.");
            rows.add(c);
        }
        rows.sort(Comparator.comparingInt(Category::id));
        commit(with(rows,state.products(),state.customers(),state.invoices(),state.lines()));
    }

    @Override public synchronized void deleteCategory(int id) {
        ensureOpen();
        Validation.require(state.products().stream().noneMatch(x->x.categoryId()==id),"Loại này đang có sản phẩm. Chuyển sản phẩm sang loại khác trước khi xóa.");
        var rows=new ArrayList<>(state.categories());
        Validation.require(rows.removeIf(x->x.id()==id),"Loại sản phẩm không còn tồn tại.");
        commit(with(rows,state.products(),state.customers(),state.invoices(),state.lines()));
    }

    @Override public synchronized void saveProduct(Product p,Product expected) {
        ensureOpen();
        Validation.product(p);
        Validation.require(state.categories().stream().anyMatch(x->x.id()==p.categoryId()),"Loại sản phẩm không tồn tại.");
        var rows=new ArrayList<>(state.products());
        var old=rows.stream().filter(x->x.sku().equalsIgnoreCase(p.sku())).findFirst();
        if(expected==null)Validation.require(old.isEmpty(),"Mã sản phẩm đã tồn tại.");
        else {
            Validation.require(old.isPresent()&&old.get().equals(expected),"Sản phẩm đã thay đổi. Hãy tải lại danh sách rồi sửa.");
            Validation.require(expected.sku().equals(p.sku()),"Không đổi mã sản phẩm đã lưu.");
            rows.remove(old.get());
        }
        rows.add(p);
        rows.sort(Comparator.comparing(Product::sku));
        commit(with(state.categories(),rows,state.customers(),state.invoices(),state.lines()));
    }

    @Override public synchronized void deleteProduct(String sku) {
        ensureOpen();
        Validation.require(state.lines().stream().noneMatch(x->x.sku().equals(sku)),"Sản phẩm đã có trên hóa đơn. Hãy chọn Ngừng kinh doanh để giữ lịch sử.");
        var rows=new ArrayList<>(state.products());
        Validation.require(rows.removeIf(x->x.sku().equals(sku)),"Sản phẩm không còn tồn tại.");
        commit(with(state.categories(),rows,state.customers(),state.invoices(),state.lines()));
    }

    @Override public synchronized void saveCustomer(Customer c) {
        ensureOpen();
        Validation.customer(c);
        var rows=new ArrayList<>(state.customers());
        if(c.id()==0) {
            int id=rows.stream().mapToInt(Customer::id).max().orElse(0)+1;
            rows.add(new Customer(id,c.name(),c.phone(),c.address(),LocalDateTime.now().withNano(0)));
        } else {
            Validation.require(rows.removeIf(x->x.id()==c.id()),"Khách hàng không còn tồn tại.");
            rows.add(c);
        }
        rows.sort(Comparator.comparingInt(Customer::id));
        commit(with(state.categories(),state.products(),rows,state.invoices(),state.lines()));
    }

    @Override public synchronized void deleteCustomer(int id) {
        ensureOpen();
        Validation.require(state.invoices().stream().noneMatch(x->x.customerId()==id),"Khách hàng đã có hóa đơn nên không thể xóa.");
        var rows=new ArrayList<>(state.customers());
        Validation.require(rows.removeIf(x->x.id()==id),"Khách hàng không còn tồn tại.");
        commit(with(state.categories(),state.products(),rows,state.invoices(),state.lines()));
    }

    @Override public synchronized int checkout(Sale sale) {
        ensureOpen();
        Validation.sale(sale);
        Validation.require(state.customers().stream().anyMatch(x->x.id()==sale.customerId()),"Khách hàng không tồn tại.");
        var products=new ArrayList<>(state.products());
        var lines=new ArrayList<>(state.lines());
        var invoices=new ArrayList<>(state.invoices());
        int id=invoices.stream().mapToInt(Invoice::id).max().orElse(0)+1;
        for(var l:sale.lines()) {
            var p=products.stream().filter(x->x.sku().equals(l.sku())).findFirst().orElseThrow(()->new StoreException("Không tìm thấy sản phẩm "+l.sku()));
            Validation.require(p.active(),p.name()+" đã ngừng kinh doanh.");
            Validation.require(p.stock()>=l.quantity(),p.name()+" không đủ tồn kho.");
            Validation.require(p.price().compareTo(l.expectedPrice())==0,"Giá "+p.name()+" đã thay đổi. Xóa dòng rồi thêm lại sản phẩm.");
            products.set(products.indexOf(p),p.withStock(p.stock()-l.quantity()));
            lines.add(new InvoiceLine(id,p.sku(),l.quantity(),p.price()));
        }
        invoices.add(new Invoice(id,sale.customerId(),LocalDateTime.now().withNano(0),sale.note()));
        commit(with(state.categories(),products,state.customers(),invoices,lines));
        return id;
    }

    @Override public String description() {
        return "Dữ liệu mẫu trên máy";
    }

    @Override public synchronized void close() {
        if(closed)return;
        closed=true;
        try {
            lock.release();
            channel.close();
        } catch(IOException ignored) {
        }
    }
}
