package vn.techstore;

import vn.techstore.data.DemoStore;
import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import vn.techstore.util.Formats;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Executable tests without a testing-framework download. Run scripts/test.sh or test.bat. */
public final class StoreTest {

    private static int passed;

    public static void main(String[] args)throws Exception {
        test("Dữ liệu mẫu và tổng tiền",StoreTest::seed);
        test("Bán hàng, tồn kho và lưu lại trên đĩa",StoreTest::salePersists);
        test("Lỗi giữa giỏ hàng không trừ tồn một phần",StoreTest::atomicSale);
        test("Không bán vượt tồn khi hai giao dịch đồng thời",StoreTest::concurrentSale);
        test("Không lưu giá cũ hoặc sản phẩm ngừng bán",StoreTest::stalePriceAndInactive);
        test("Khóa chính, liên kết và giữ lịch sử",StoreTest::constraints);
        test("Phát hiện sửa sản phẩm trên dữ liệu cũ",StoreTest::optimisticEdit);
        test("Validation và nhập giá",StoreTest::inputValidation);
        test("Xuất CSV và chống công thức",StoreTest::csv);
        test("Không tự ghi đè tệp hỏng",StoreTest::corruptFile);
        test("Chỉ cho một phiên mở dữ liệu mẫu",StoreTest::singleProcess);
        test("Ghi tệp lỗi không thay đổi dữ liệu trong bộ nhớ",StoreTest::writeFailure);
        System.out.println("PASS: "+passed+" nhóm kiểm thử.");
    }

    @FunctionalInterface private interface Check {
        void run()throws Exception;
    }

    private static void test(String name,Check check)throws Exception {
        check.run();
        passed++;
        System.out.println("  OK  "+name);
    }

    private static Path file()throws Exception {
        return Files.createTempDirectory("techstore-test-").resolve("demo.tsdb");
    }

    private static CartLine line(String sku,int qty,int price) {
        return new CartLine(sku,qty,BigDecimal.valueOf(price));
    }

    private static Sale sale(CartLine...lines) {
        return new Sale(3,"Kiểm thử",List.of(lines));
    }

    private static void equal(Object a,Object b) {
        if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Thao tác không hợp lệ đã được chấp nhận");
        } catch(StoreException expected) {
        }
    }

    private static void seed()throws Exception {
        try(var store=new DemoStore(file())) {
            var s=store.load();
            equal(s.categories().size(),3);
            equal(s.products().size(),6);
            equal(s.customers().size(),3);
            equal(s.invoices().size(),3);
            equal(s.lines().size(),6);
            equal(s.products().stream().mapToInt(Product::stock).sum(),76);
            equal(s.invoiceTotal(1),new BigDecimal("500000.00"));
            equal(s.invoiceTotal(2),new BigDecimal("950000.00"));
            equal(s.invoiceTotal(3),new BigDecimal("1000000.00"));
        }
    }

    private static void salePersists()throws Exception {
        Path path=file();
        int id;
        try(var store=new DemoStore(path)) {
            id=store.checkout(sale(line("SP001",2,150000),line("SP003",1,200000)));
            equal(store.load().product("SP001").stock(),16);
            equal(store.load().invoiceTotal(id),new BigDecimal("500000.00"));
            var p=store.load().product("SP001");
            store.saveProduct(new Product(p.sku(),p.categoryId(),p.name(),p.unit(),new BigDecimal("175000"),p.stock(),p.warrantyMonths(),true),p);
            equal(store.load().invoiceTotal(id),new BigDecimal("500000.00"));
        }
        try(var reopened=new DemoStore(path)) {
            equal(reopened.load().invoices().size(),4);
            equal(reopened.load().product("SP001").stock(),16);
            equal(reopened.load().invoiceTotal(id),new BigDecimal("500000.00"));
        }
    }

    private static void atomicSale()throws Exception {
        try(var store=new DemoStore(file())) {
            var before=store.load();
            rejects(()->store.checkout(sale(line("SP001",1,150000),line("SP006",999,750000))));
            equal(store.load(),before);
            rejects(()->store.checkout(new Sale(999,"",List.of(line("SP001",1,150000)))));
            equal(store.load(),before);
        }
    }

    private static void concurrentSale()throws Exception {
        try(var store=new DemoStore(file())) {
            var executor=Executors.newFixedThreadPool(2);
            try {
                var start=new CountDownLatch(1);
                Callable<Boolean> buy=()-> {
                    start.await();
                    try {
                        store.checkout(sale(line("SP006",5,750000)));
                        return true;
                    } catch(StoreException ex) {
                        return false;
                    }
                };
                var a=executor.submit(buy);
                var b=executor.submit(buy);
                start.countDown();
                int success=(a.get()?1:0)+(b.get()?1:0);
                equal(success,1);
                equal(store.load().product("SP006").stock(),2);
                equal(store.load().invoices().size(),4);
            } finally {
                executor.shutdownNow();
            }
        }
    }

    private static void stalePriceAndInactive()throws Exception {
        try(var store=new DemoStore(file())) {
            rejects(()->store.checkout(sale(line("SP001",1,100000))));
            var p=store.load().product("SP001");
            store.saveProduct(new Product(p.sku(),p.categoryId(),p.name(),p.unit(),p.price(),p.stock(),p.warrantyMonths(),false),p);
            rejects(()->store.checkout(sale(line("SP001",1,150000))));
            equal(store.load().product("SP001").stock(),18);
        }
    }

    private static void constraints()throws Exception {
        try(var store=new DemoStore(file())) {
            rejects(()->store.saveCategory(new Category(0,"Chuột","")));
            rejects(()->store.deleteCategory(1));
            rejects(()->store.deleteProduct("SP001"));
            rejects(()->store.deleteCustomer(1));
            var p=store.load().product("SP001");
            rejects(()->store.saveProduct(p,null));
            rejects(()->store.checkout(sale(line("SP001",1,150000),line("SP001",1,150000))));
            store.saveCategory(new Category(0,"Cáp sạc","Cáp USB"));
            int cat=store.load().categories().stream().filter(c->c.name().equals("Cáp sạc")).findFirst().orElseThrow().id();
            store.saveProduct(new Product("CAP001",cat,"Cáp USB","Sợi",new BigDecimal("50000"),5,0,true),null);
            rejects(()->store.deleteCategory(cat));
            store.deleteProduct("CAP001");
            store.deleteCategory(cat);
            equal(store.load().categories().size(),3);
            equal(store.load().products().size(),6);
        }
    }

    private static void optimisticEdit()throws Exception {
        try(var store=new DemoStore(file())) {
            var old=store.load().product("SP001");
            store.checkout(sale(line("SP001",1,150000)));
            rejects(()->store.saveProduct(old.withStock(50),old));
            equal(store.load().product("SP001").stock(),17);
        }
    }

    private static void inputValidation() {
        rejects(()->Validation.sale(sale()));
        rejects(()->Validation.sale(sale(line("SP001",0,150000))));
        rejects(()->Validation.price(new BigDecimal("-1")));
        rejects(()->Validation.customer(new Customer(0,"A","09abc","",java.time.LocalDateTime.now())));
        rejects(()->Validation.category(new Category(0,"   ","")));
        rejects(()->Formats.parseMoney("150.000"));
        equal(Formats.parseMoney("150000"),new BigDecimal("150000"));
        equal(Formats.parseMoney("150000,50"),new BigDecimal("150000.50"));
    }

    private static void csv()throws Exception {
        equal(Exports.csvCell("=1+1"),"\"'=1+1\"");
        equal(Exports.csvCell("  @SUM(A1)"),"\"'  @SUM(A1)\"");
        equal(Exports.csvCell("a,\"b\""),"\"a,\"\"b\"\"\"");
        Path path=Files.createTempFile("techstore-export-",".csv");
        Exports.csv(path,List.of("Tên"),List.of(List.of("Chuột")));
        String text=Files.readString(path);
        if(!text.startsWith("\uFEFF")||!text.contains("Chuột"))throw new AssertionError("CSV encoding");
        equal(Exports.html("<b>&'\""),"&lt;b&gt;&amp;&#39;&quot;");
    }

    private static void corruptFile()throws Exception {
        Path path=file();
        try(var s=new DemoStore(path)) {
            s.load();
        }
        byte[] bytes=Files.readAllBytes(path);
        bytes[20]^=1;
        Files.write(path,bytes);
        rejects(()->new DemoStore(path));
        if(!Arrays.equals(bytes,Files.readAllBytes(path)))throw new AssertionError("Tệp hỏng đã bị ghi đè");
    }

    private static void singleProcess()throws Exception {
        Path path=file();
        try(var s=new DemoStore(path)) {
            rejects(()->new DemoStore(path));
        }
        try(var reopened=new DemoStore(path)) {
            equal(reopened.load().products().size(),6);
        }
    }

    private static void writeFailure()throws Exception {
        Path path=file();
        try(var store=new DemoStore(path)) {
            var before=store.load();
            Files.delete(path);
            Files.createDirectory(path);
            Files.writeString(path.resolve("block"),"block");
            rejects(()->store.saveCategory(new Category(0,"Thử lỗi ghi","")));
            equal(store.load(),before);
        }
    }
}
