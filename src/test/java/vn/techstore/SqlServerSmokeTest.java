package vn.techstore;

import vn.techstore.data.*;
import vn.techstore.model.Models.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/** Opt-in integration test; point TECHSTORE_TEST_DB_URL to a dedicated TechStoreTestDB. */
public final class SqlServerSmokeTest {

    public static void main(String[] args)throws Exception {
        String url=System.getenv("TECHSTORE_TEST_DB_URL");
        if(url==null||!url.toLowerCase(Locale.ROOT).matches(".*databasename=techstoretestdb(;.*)?")) throw new IllegalArgumentException("Chỉ chạy với TECHSTORE_TEST_DB_URL chứa databaseName=TechStoreTestDB.");
        AppConfig base=AppConfig.load();
        var config=new AppConfig(url,base.user(),base.password(),base.demoFile());
        var store=new JdbcStore(config);
        String suffix=UUID.randomUUID().toString().substring(0,8);
        String categoryName="IT-"+suffix,sku="IT-"+suffix;
        int categoryId=0,customerId=0,invoiceId=0;
        try {
            store.saveCategory(new Category(0,categoryName,"Integration test"));
            var s=store.load();
            categoryId=s.categories().stream().filter(c->c.name().equals(categoryName)).findFirst().orElseThrow().id();
            store.saveProduct(new Product(sku,categoryId,"Kiểm thử SQL Server","Cái",BigDecimal.valueOf(10000),2,12,true),null);
            store.saveCustomer(new Customer(0,categoryName,"","",java.time.LocalDateTime.now()));
            customerId=store.load().customers().stream().filter(c->c.name().equals(categoryName)).findFirst().orElseThrow().id();
            invoiceId=store.checkout(new Sale(customerId,"Test",List.of(new CartLine(sku,1,BigDecimal.valueOf(10000)))));
            s=store.load();
            if(s.product(sku).stock()!=1||s.invoiceTotal(invoiceId).compareTo(BigDecimal.valueOf(10000))!=0)throw new AssertionError("Checkout result");
            try {
                store.checkout(new Sale(customerId,"Must rollback",List.of(new CartLine(sku,2,BigDecimal.valueOf(10000)))));
                throw new AssertionError("Oversell accepted");
            } catch(vn.techstore.service.StoreException expected) {
            }
            if(store.load().product(sku).stock()!=1)throw new AssertionError("Rollback failed");
            System.out.println("PASS: SQL Server checkout, foreign keys and rollback.");
        } finally {
            // Cleanup is restricted to the exact temporary fixture, in the dedicated test database.
            try(var c=DriverManager.getConnection(url,config.user(),config.password())) {
                c.setAutoCommit(false);
                for(String sql:List.of("DELETE dbo.ChiTietHoaDon WHERE MaHD=?","DELETE dbo.HoaDon WHERE MaHD=?"))try(var p=c.prepareStatement(sql)) {
                    p.setInt(1,invoiceId);
                    p.executeUpdate();
                }
                try(var p=c.prepareStatement("DELETE dbo.SanPham WHERE MaSP=?")) {
                    p.setString(1,sku);
                    p.executeUpdate();
                }
                try(var p=c.prepareStatement("DELETE dbo.KhachHang WHERE MaKH=?")) {
                    p.setInt(1,customerId);
                    p.executeUpdate();
                }
                try(var p=c.prepareStatement("DELETE dbo.LoaiSanPham WHERE MaLoai=?")) {
                    p.setInt(1,categoryId);
                    p.executeUpdate();
                }
                c.commit();
            }
        }
    }
}
