package vn.techstore.data;

import vn.techstore.model.Models.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;

final class SampleData {

    private SampleData() {
    }
    static Snapshot create() {
        var today = LocalDate.now();
        var created = LocalDateTime.now().withNano(0);
        return new Snapshot( List.of(new Category(1,"Chuột","Chuột máy tính"), new Category(2,"Bàn phím","Bàn phím máy tính"), new Category(3,"Tai nghe","Tai nghe có dây và không dây")), List.of(product("SP001",1,"Chuột có dây M100",150000,18,12), product("SP002",1,"Chuột không dây M200",250000,14,12), product("SP003",2,"Bàn phím văn phòng K100",200000,17,12), product("SP004",2,"Bàn phím cơ K200",650000,9,24), product("SP005",3,"Tai nghe có dây H100",300000,11,12), product("SP006",3,"Tai nghe không dây H200",750000,7,24)), List.of(new Customer(1,"Khách hàng mẫu A","0900000001","Hà Nội",created), new Customer(2,"Khách hàng mẫu B","0900000002","Hà Nội",created), new Customer(3,"Khách lẻ","","",created)), List.of(new Invoice(1,1,today.minusDays(2).atTime(9,0),"Hóa đơn mẫu 1"), new Invoice(2,2,today.minusDays(1).atTime(10,30),"Hóa đơn mẫu 2"), new Invoice(3,3,today.atTime(14,0),"Hóa đơn mẫu 3")), List.of(line(1,"SP001",2,150000),line(1,"SP003",1,200000),line(2,"SP004",1,650000), line(2,"SP005",1,300000),line(3,"SP002",1,250000),line(3,"SP006",1,750000)));
    }

    private static Product product(String sku,int category,String name,int price,int stock,int warranty) {
        return new Product(sku,category,name,"Cái",BigDecimal.valueOf(price),stock,warranty,true);
    }

    private static InvoiceLine line(int invoice,String sku,int qty,int price) {
        return new InvoiceLine(invoice,sku,qty,BigDecimal.valueOf(price));
    }
}
