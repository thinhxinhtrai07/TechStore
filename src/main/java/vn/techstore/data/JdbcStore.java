package vn.techstore.data;

import vn.techstore.model.Models.*;
import vn.techstore.service.*;
import java.sql.*;
import java.util.*;
import java.util.logging.Logger;

/** JDBC implementation for the five-table SQL Server schema in database/TechStoreDB.sql. */
public final class JdbcStore implements Store {

    private static final Logger LOG=Logger.getLogger(JdbcStore.class.getName());

    private final AppConfig config;

    public JdbcStore(AppConfig config) {
        this.config=config;
        try {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
        } catch(ClassNotFoundException ex) {
            throw new StoreException("Chưa có JDBC Driver. Chạy scripts/download-driver.ps1 hoặc làm theo README để đặt mssql-jdbc vào thư mục lib.");
        }
    }

    private Connection open() throws SQLException {
        var properties=new Properties();
        properties.setProperty("user",config.user());
        properties.setProperty("password",config.password());
        return DriverManager.getConnection(config.url(),properties);
    }

    @FunctionalInterface private interface Work<T> {
        T run(Connection connection)throws SQLException;
    }

    private <T> T transaction(Work<T> work) {
        try(var c=open()) {
            c.setAutoCommit(false);
            try {
                T result=work.run(c);
                c.commit();
                return result;
            } catch(SQLException|RuntimeException ex) {
                try {
                    c.rollback();
                } catch(SQLException rollback) {
                    ex.addSuppressed(rollback);
                }
                throw ex;
            }
        } catch(SQLException ex) {
            throw translate(ex);
        }
    }

    private StoreException translate(SQLException ex) {
        LOG.warning("SQL Server operation failed; SQLState="+ex.getSQLState()+", error="+ex.getErrorCode());
        String message=switch(ex.getErrorCode()) {
            case 2601,2627 -> "Mã hoặc tên duy nhất đã tồn tại. Kiểm tra dữ liệu vừa nhập.";
            case 547 -> "Dữ liệu vi phạm ràng buộc. Bản ghi có thể đang được sử dụng hoặc giá trị nhập nằm ngoài giới hạn.";
            case 1205 -> "Có giao dịch đồng thời. Dữ liệu chưa được lưu; hãy tải lại rồi thử lại.";
            case 18456 -> "SQL Server từ chối đăng nhập. Kiểm tra tài khoản và mật khẩu.";
            case 208 -> "Chưa có đủ bảng dữ liệu. Chạy database/TechStoreDB.sql trên đúng cơ sở dữ liệu.";
            default -> "Không thực hiện được thao tác với SQL Server. Kiểm tra kết nối, quyền truy cập và cấu hình trong README.";
        };
        return new StoreException(message,ex);
    }

    private PreparedStatement statement(Connection c,String sql)throws SQLException {
        var ps=c.prepareStatement(sql);
        ps.setQueryTimeout(15);
        return ps;
    }

    private static String string(ResultSet r,String column)throws SQLException {
        return Objects.toString(r.getString(column),"");
    }

    @Override public Snapshot load() {
        return transaction(c-> {
            c.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            var categories=new ArrayList<Category>();
            var products=new ArrayList<Product>();
            var customers=new ArrayList<Customer>();
            var invoices=new ArrayList<Invoice>();
            var lines=new ArrayList<InvoiceLine>();
            try(var ps=statement(c,"SELECT MaLoai,TenLoai,MoTa FROM dbo.LoaiSanPham ORDER BY MaLoai");var r=ps.executeQuery()) {
                while(r.next())categories.add(new Category(r.getInt("MaLoai"),r.getString("TenLoai"),string(r,"MoTa")));
            }
            try(var ps=statement(c,"SELECT * FROM dbo.SanPham ORDER BY MaSP");var r=ps.executeQuery()) {
                while(r.next())products.add(new Product(r.getString("MaSP"),r.getInt("MaLoai"),r.getString("TenSP"),r.getString("DonViTinh"),r.getBigDecimal("GiaBan"),r.getInt("SoLuongTon"),r.getInt("BaoHanhThang"),r.getBoolean("DangKinhDoanh")));
            }
            try(var ps=statement(c,"SELECT * FROM dbo.KhachHang ORDER BY MaKH");var r=ps.executeQuery()) {
                while(r.next())customers.add(new Customer(r.getInt("MaKH"),r.getString("TenKH"),string(r,"SoDienThoai"),string(r,"DiaChi"),r.getTimestamp("NgayTao").toLocalDateTime()));
            }
            try(var ps=statement(c,"SELECT * FROM dbo.HoaDon ORDER BY MaHD DESC");var r=ps.executeQuery()) {
                while(r.next())invoices.add(new Invoice(r.getInt("MaHD"),r.getInt("MaKH"),r.getTimestamp("NgayLap").toLocalDateTime(),string(r,"GhiChu")));
            }
            try(var ps=statement(c,"SELECT MaHD,MaSP,SoLuong,DonGia FROM dbo.ChiTietHoaDon ORDER BY MaHD,MaSP");var r=ps.executeQuery()) {
                while(r.next())lines.add(new InvoiceLine(r.getInt("MaHD"),r.getString("MaSP"),r.getInt("SoLuong"),r.getBigDecimal("DonGia")));
            }
            return new Snapshot(categories,products,customers,invoices,lines);
        });
    }

    @Override public void saveCategory(Category category) {
        Validation.category(category);
        transaction(c-> {
            boolean insert=category.id()==0;
            try(var ps=statement(c,insert?"INSERT dbo.LoaiSanPham(TenLoai,MoTa) VALUES (?,?)":"UPDATE dbo.LoaiSanPham SET TenLoai=?,MoTa=? WHERE MaLoai=?")) {
                ps.setString(1,category.name());
                ps.setString(2,category.description());
                if(!insert)ps.setInt(3,category.id());
                Validation.require(ps.executeUpdate()==1,"Loại sản phẩm không còn tồn tại.");
            }
            return null;
        });
    }

    @Override public void deleteCategory(int id) {
        delete("DELETE dbo.LoaiSanPham WHERE MaLoai=?",id);
    }

    @Override public void saveProduct(Product product,Product expected) {
        Validation.product(product);
        if(expected!=null)Validation.require(expected.sku().equals(product.sku()),"Không đổi mã sản phẩm đã lưu.");
        transaction(c-> {
            String sql=expected==null? "INSERT dbo.SanPham(MaLoai,TenSP,DonViTinh,GiaBan,SoLuongTon,BaoHanhThang,DangKinhDoanh,MaSP) VALUES (?,?,?,?,?,?,?,?)": "UPDATE dbo.SanPham SET MaLoai=?,TenSP=?,DonViTinh=?,GiaBan=?,SoLuongTon=?,BaoHanhThang=?,DangKinhDoanh=? WHERE MaSP=? AND MaLoai=? AND TenSP=? AND DonViTinh=? AND GiaBan=? AND SoLuongTon=? AND BaoHanhThang=? AND DangKinhDoanh=?";
            try(var ps=statement(c,sql)) {
                bindProduct(ps,product,1);
                ps.setString(8,product.sku());
                if(expected!=null)bindProduct(ps,expected,9);
                Validation.require(ps.executeUpdate()==1,"Sản phẩm đã thay đổi. Hãy tải lại danh sách rồi sửa.");
            }
            return null;
        });
    }

    private void bindProduct(PreparedStatement ps,Product p,int offset)throws SQLException {
        ps.setInt(offset,p.categoryId());
        ps.setString(offset+1,p.name());
        ps.setString(offset+2,p.unit());
        ps.setBigDecimal(offset+3,p.price());
        ps.setInt(offset+4,p.stock());
        ps.setInt(offset+5,p.warrantyMonths());
        ps.setBoolean(offset+6,p.active());
    }

    @Override public void deleteProduct(String sku) {
        transaction(c-> {
            try(var ps=statement(c,"DELETE dbo.SanPham WHERE MaSP=?")) {
                ps.setString(1,sku);
                Validation.require(ps.executeUpdate()==1,"Sản phẩm không còn tồn tại.");
            }
            return null;
        });
    }

    @Override public void saveCustomer(Customer customer) {
        Validation.customer(customer);
        transaction(c-> {
            boolean insert=customer.id()==0;
            try(var ps=statement(c,insert?"INSERT dbo.KhachHang(TenKH,SoDienThoai,DiaChi) VALUES (?,?,?)":"UPDATE dbo.KhachHang SET TenKH=?,SoDienThoai=?,DiaChi=? WHERE MaKH=?")) {
                ps.setString(1,customer.name());
                if(customer.phone().isBlank())ps.setNull(2,Types.VARCHAR);
                else ps.setString(2,customer.phone());
                ps.setString(3,customer.address());
                if(!insert)ps.setInt(4,customer.id());
                Validation.require(ps.executeUpdate()==1,"Khách hàng không còn tồn tại.");
            }
            return null;
        });
    }

    @Override public void deleteCustomer(int id) {
        delete("DELETE dbo.KhachHang WHERE MaKH=?",id);
    }

    private void delete(String sql,int id) {
        transaction(c-> {
            try(var ps=statement(c,sql)) {
                ps.setInt(1,id);
                Validation.require(ps.executeUpdate()==1,"Bản ghi không còn tồn tại.");
            }
            return null;
        });
    }

    @Override public int checkout(Sale sale) {
        Validation.sale(sale);
        return transaction(c-> {
            // A stable lock order reduces deadlocks when two cashiers sell the same SKUs.
            var ordered=sale.lines().stream().sorted(Comparator.comparing(CartLine::sku)).toList();
            for(var line:ordered) {
                try(var ps=statement(c,"UPDATE dbo.SanPham SET SoLuongTon=SoLuongTon-? WHERE MaSP=? AND DangKinhDoanh=1 AND SoLuongTon>=? AND GiaBan=?")) {
                    ps.setInt(1,line.quantity());
                    ps.setString(2,line.sku());
                    ps.setInt(3,line.quantity());
                    ps.setBigDecimal(4,line.expectedPrice());
                    Validation.require(ps.executeUpdate()==1,"Sản phẩm "+line.sku()+" đã đổi giá, ngừng bán hoặc không đủ tồn. Hãy tải lại và kiểm tra giỏ hàng.");
                }
            }
            int invoiceId;
            try(var ps=c.prepareStatement("INSERT dbo.HoaDon(MaKH,GhiChu) VALUES (?,?)",Statement.RETURN_GENERATED_KEYS)) {
                ps.setQueryTimeout(15);
                ps.setInt(1,sale.customerId());
                ps.setString(2,sale.note());
                ps.executeUpdate();
                try(var keys=ps.getGeneratedKeys()) {
                    if(!keys.next())throw new SQLException("No generated invoice key");
                    invoiceId=keys.getInt(1);
                }
            }
            try(var ps=statement(c,"INSERT dbo.ChiTietHoaDon(MaHD,MaSP,SoLuong,DonGia) VALUES (?,?,?,?)")) {
                for(var line:ordered) {
                    ps.setInt(1,invoiceId);
                    ps.setString(2,line.sku());
                    ps.setInt(3,line.quantity());
                    ps.setBigDecimal(4,line.expectedPrice());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return invoiceId;
        });
    }

    @Override public String description() {
        return "SQL Server · TechStoreDB";
    }
}
