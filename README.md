# TechStore

Ứng dụng desktop Java quản lý cửa hàng phụ kiện máy tính, sử dụng Swing và JDBC SQL Server. Source bám theo thiết kế CSDL gồm **Loại sản phẩm, Sản phẩm, Khách hàng, Hóa đơn, Chi tiết hóa đơn**.

![Màn hình bán hàng](docs/screenshots/sale.png)

## Chức năng

- Thêm, sửa, xóa loại hàng, sản phẩm và khách hàng; tìm kiếm tiếng Việt có hoặc không dấu.
- Lọc sản phẩm theo loại, trạng thái kinh doanh hoặc tồn kho thấp.
- Bán hàng với giỏ hàng, cộng dồn cùng mã, sửa số lượng và chọn khách mua.
- Kiểm tra tồn và giá trước khi ghi nhận thanh toán. Hóa đơn, dòng hàng và thay đổi tồn được lưu cùng một giao dịch.
- Giữ đơn giá lịch sử khi giá niêm yết thay đổi. Hóa đơn đã lưu chỉ được xem, xuất và in lại.
- Tra cứu hóa đơn theo khách, mã, khoảng ngày; thống kê doanh thu và số lượng đã bán.
- Xuất CSV UTF-8 để mở bằng Excel; chứng từ HTML được tạo trong ứng dụng và in qua hộp thoại hệ thống.
- Chế độ dữ liệu mẫu hoạt động ngoại tuyến, không yêu cầu cài SQL Server để thử giao diện.

Ứng dụng có phạm vi một cửa hàng, thanh toán ngay. Không có phân quyền tài khoản, công nợ, nhà cung cấp, nhập hàng, đổi trả hoặc hóa đơn điện tử. Tồn có thể điều chỉnh khi sửa sản phẩm; giao dịch sửa sẽ bị từ chối nếu dữ liệu sản phẩm đã thay đổi kể từ lúc mở form.

## Chạy nhanh trên Windows

Yêu cầu **JDK 17 trở lên**. Kiểm tra bằng `java -version` trong CMD. Nếu phải build từ source, cần JDK đầy đủ, không chỉ JRE.

1. Giải nén toàn bộ thư mục `TechStore`.
2. Nhấp đúp **`start.bat`**.
3. Chọn **Mở dữ liệu mẫu trên máy** ở cửa sổ đầu tiên.

Bản ZIP có `dist/TechStore.jar` đã biên dịch. Khi clone source từ GitHub, lần chạy đầu tự build bằng công cụ của JDK; không cần Maven để chạy dữ liệu mẫu.

Chạy thẳng chế độ mẫu bằng CMD:

```bat
start.bat --demo
```

Dữ liệu mẫu được lưu tại `%USERPROFILE%\.techstore\demo.tsdb`, giữ nguyên giữa các lần mở. Chỉ lần đầu mới tạo mẫu. Ba hóa đơn mẫu được đặt vào hôm nay và hai ngày trước để biểu đồ có dữ liệu; số lượng, giá và tổng tiền mẫu khớp tài liệu thiết kế. Tệp SQL gốc vẫn giữ ngày 28–30/10/2026.

Nếu muốn một bộ mẫu mới, đóng phần mềm và đặt `TECHSTORE_DATA_DIR` thành một thư mục mới; dữ liệu cũ được giữ nguyên:

```bat
set TECHSTORE_DATA_DIR=C:\TechStoreDemoMoi
start.bat --demo
```

Linux hoặc macOS:

```sh
bash start.sh --demo
```

## Kết nối SQL Server

### 1 Tạo cơ sở dữ liệu

Mở SQL Server Management Studio, kết nối bằng tài khoản có quyền tạo CSDL, mở `database/TechStoreDB.sql`, bật **Query → SQLCMD Mode**, sau đó Execute toàn bộ tệp.

Tệp tạo TechStoreDB với 5 bảng, 4 khóa ngoại, các CHECK, DEFAULT, chỉ mục, view và dữ liệu mẫu. Nếu TechStoreDB đã tồn tại, tệp dừng; không xóa hoặc ghi đè dữ liệu đang có. Nếu đã tạo đúng CSDL từ báo cáo trước thì dùng luôn, không chạy lại INSERT mẫu.

Mô hình quan hệ:

![Mô hình cơ sở dữ liệu](docs/database-model.png)

### 2 Cài JDBC Driver

Trong PowerShell tại thư mục dự án:

```powershell
powershell -File .\scripts\download-driver.ps1
```

Script tải `mssql-jdbc-13.2.1.jre11.jar` từ Maven Central qua HTTPS, đối chiếu checksum của kho rồi đặt trong `lib/`. Nếu chính sách PowerShell của máy chặn script, tải JAR từ [Microsoft JDBC Driver](https://github.com/microsoft/mssql-jdbc/releases/tag/v13.2.1) và đặt trong `lib/` bằng tay, hoặc dùng cách build Maven bên dưới. Không cần thay đổi chính sách hệ thống để chạy ứng dụng.

### 3 Cấu hình kết nối

Sao chép `config/application.example.properties` thành `config/application.properties`, sửa URL và tên đăng nhập cho máy đang dùng. Tệp cấu hình riêng đã có trong `.gitignore`.

```properties
db.url=jdbc:sqlserver://localhost:1433;databaseName=TechStoreDB;encrypt=true;trustServerCertificate=false;loginTimeout=8
db.user=techstore_app
```

Mật khẩu có thể nhập tại cửa sổ đầu tiên. Phần mềm không tự ghi mật khẩu xuống đĩa. Để chạy bằng dòng lệnh, dùng các biến môi trường sau:

```bat
set TECHSTORE_DB_URL=jdbc:sqlserver://localhost:1433;databaseName=TechStoreDB;encrypt=true;trustServerCertificate=false;loginTimeout=8
set TECHSTORE_DB_USER=techstore_app
set TECHSTORE_DB_PASSWORD=MAT_KHAU_CUA_BAN
start.bat --sqlserver
```

Ví dụ tài khoản ở trên là tên minh họa; dự án không tự tạo login. Dùng SQL Server Authentication với tài khoản được cấp quyền SELECT, INSERT, UPDATE, DELETE trên các bảng ứng dụng. Không dùng `sa` làm tài khoản ứng dụng khi triển khai.

Trong phòng thực hành với SQL Server **trên chính máy cá nhân** dùng chứng chỉ tự ký, có thể đổi riêng URL thành `encrypt=true;trustServerCertificate=true`. Khi kết nối máy chủ thực tế, dùng chứng chỉ tin cậy và giữ `trustServerCertificate=false`. Xem [hướng dẫn Microsoft](https://learn.microsoft.com/en-us/sql/connect/jdbc/connecting-with-ssl-encryption).

Nếu không kết nối được, kiểm tra dịch vụ SQL Server, TCP/IP đã bật, cổng instance, chế độ xác thực SQL Server và quyền của login. Không mặc định mọi instance Express đều dùng cổng 1433.

## Build và kiểm thử

Không cần thư viện ngoài để biên dịch phần mềm hoặc chạy dữ liệu mẫu:

```bat
scripts\build.bat
scripts\test.bat
```

```sh
bash scripts/build.sh
bash scripts/test.sh
```

Kết quả build là `dist/TechStore.jar`. Có thể chạy trực tiếp `java -jar dist/TechStore.jar --demo`. Với SQL Server, dùng `start.bat`/`start.sh` để tự thêm `lib/*` vào classpath.

Dự án có `pom.xml` để mở trong IntelliJ IDEA, NetBeans hoặc Eclipse dưới dạng Maven. Nếu có Maven:

```sh
mvn clean package
java -cp "target/TechStore.jar:target/lib/*" vn.techstore.Main
```

Trên Windows, dùng dấu `;` thay cho `:` trong classpath. Maven tải JDBC Driver và chép vào `target/lib/`; chạy toàn bộ test của backend mẫu trong giai đoạn `test`. Sau khi build bằng Maven, lệnh trên chạy JAR ở `target/`, còn các script start dùng `dist/`.

Xem [kiểm thử và giới hạn xác minh](docs/TESTING.md) để chạy integration test riêng với SQL Server.

## Cấu trúc source

| Thư mục | Nội dung |
|---|---|
| `src/main/java/vn/techstore/model` | Record bất biến của 5 thực thể, giỏ hàng và snapshot |
| `src/main/java/vn/techstore/data` | Store interface, JDBC SQL Server, backend mẫu và định dạng lưu tệp |
| `src/main/java/vn/techstore/service` | Validation, lỗi nghiệp vụ, xuất CSV và chứng từ |
| `src/main/java/vn/techstore/ui` | Các màn hình Swing, form, theme và tác vụ nền |
| `src/test/java` | Kiểm thử nghiệp vụ tự chạy; integration test SQL Server theo yêu cầu |
| `database` | Script SQL Server khớp tài liệu CSDL |
| `config` | Cấu hình mẫu, không chứa mật khẩu thật |
| `scripts` | Build, test, tải JDBC Driver |
| `docs` | Kiến trúc, kịch bản demo, ảnh giao diện, hướng dẫn kiểm thử |

Chi tiết về transaction, đồng thời và lưu dữ liệu: [ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Đưa lên GitHub

Tạo một repository trống rồi chạy tại thư mục `TechStore`:

```sh
git init
git add .
git commit -m "Build TechStore desktop application"
git branch -M main
git remote add origin https://github.com/TEN_CUA_BAN/techstore.git
git push -u origin main
```

Đổi URL thành repository của bạn. `.gitignore` loại thư mục build, JAR, JDBC Driver, dữ liệu mẫu và cấu hình chứa thông tin kết nối. Ảnh giao diện và tài liệu đi kèm source. Workflow GitHub Actions build và chạy test với JDK 17; không kết nối SQL Server của máy cá nhân.

Kịch bản thuyết trình khoảng 5 phút: [DEMO.md](docs/DEMO.md).

## Giấy phép

Source sử dụng MIT License. JDBC Driver của Microsoft tuân theo giấy phép riêng của thư viện; không được nhúng sẵn trong source hoặc JAR ứng dụng.
