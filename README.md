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

## Chạy trên Windows — bản cập nhật thiết lập SQL

Yêu cầu JDK 17 trở lên. Bản ZIP đã có `dist/TechStore.jar`; khi clone GitHub mà chưa có JAR, `start.bat` tự build bằng JDK. Không cần Maven để mở ứng dụng.

### Cập nhật dự án đã nộp

Đóng TechStore. Giải nén bản cập nhật, mở thư mục `TechStore` bên trong và chép toàn bộ nội dung vào thư mục dự án đang có, chọn thay thế tệp trùng. Giữ thư mục `.git` và cấu hình cá nhân hiện có. Bản cập nhật không chứa mật khẩu, không chứa tệp dữ liệu mẫu của người dùng.

Nếu dùng VS Code, mở lại đúng thư mục dự án rồi chạy `start.bat`, không chạy JAR cũ trong một thư mục giải nén khác.

### Mở bằng SQL Server

1. Nhấp đúp **`start.bat`**. Ứng dụng tìm các SQL Server đã cài trên Windows; có thể bấm **Tìm SQL trên máy** để chọn lại.
2. Giữ tên CSDL `TechStoreDB`. Nhập **tài khoản SQL Server đang có** và mật khẩu của tài khoản đó. Nếu đã cài SQL bằng tài khoản `sa`, dùng `sa` cùng mật khẩu đã đặt khi cài. Dự án không có mật khẩu mặc định và không tự tạo login `techstore_app`.
3. Bấm **Thiết lập và mở cửa hàng**. Lần đầu có Internet, ứng dụng tự tải JDBC Driver chính thức; sau đó tự tạo CSDL, 5 bảng, ràng buộc và dữ liệu ban đầu nếu CSDL chưa có hoặc còn trống. Không cần mở SSMS để chạy script bằng tay.

Nếu báo chưa liên lạc được SQL trên máy: chọn đúng instance, bấm **Chuẩn bị kết nối SQL trên máy này**, đọc hộp thoại xác nhận và chấp thuận quyền Administrator của Windows. Công cụ khởi động dịch vụ nếu đang dừng; nếu TCP đang tắt, bật TCP chỉ trên địa chỉ loopback và khởi động lại dịch vụ. Việc khởi động lại có thể ngắt các phiên SQL đang mở. Công cụ không đổi chế độ xác thực, tài khoản, mật khẩu hay dữ liệu. Nếu TCP đã bật, giữ nguyên cấu hình cổng đang có.

**Cần cài SQL Server Database Engine trước.** Chỉ cài SSMS chưa đủ. Lần tạo CSDL đầu, login cần quyền tạo database và bảng; các lần mở sau cần quyền sử dụng CSDL. Phần mềm không cài lại SQL Server và không đặt lại mật khẩu cho bạn.

CSDL đã có đủ bảng được mở nguyên trạng, không chèn lại dữ liệu mẫu. CSDL có bảng nhưng thiếu cấu trúc sẽ bị từ chối để tránh ghi đè. Có thể chọn tên CSDL mới nếu muốn tạo bộ riêng. Lỗi giữa lúc tạo bảng sẽ rollback phần tạo bảng; database mới có thể vẫn tồn tại ở trạng thái trống để thử lại.

Tên máy chủ, tên CSDL và tên tài khoản lần kết nối thành công được nhớ tại `%USERPROFILE%\.techstore\connection.properties`. Mật khẩu chỉ dùng trong phiên, không được tự lưu vào tệp. Biến môi trường có ưu tiên cao nhất khi được cấu hình.

### Chạy thử ngoại tuyến

Nhấp đúp **`CHAY_THU_NGAY.bat`**, hoặc bấm **Mở dữ liệu mẫu trên máy** trong cửa sổ đầu tiên. Chế độ này không dùng SQL Server. Dữ liệu được giữ tại `%USERPROFILE%\.techstore\demo.tsdb` qua các lần mở; cập nhật ứng dụng không đặt lại dữ liệu đó.

```bat
start.bat --demo
```

Linux/macOS: `bash start.sh --demo`. Tự tìm và chuẩn bị dịch vụ SQL cục bộ là chức năng dành cho Windows; trên hệ điều hành khác nhập địa chỉ máy chủ SQL đang hoạt động.

### Cấu hình bằng tệp hoặc dòng lệnh

Giao diện đã có các ô thông thường để nhập kết nối. Nếu cần cấu hình cố định, sao chép `config/application.example.properties` thành `config/application.properties` và sửa tên tài khoản có thật. Không đưa cấu hình cá nhân hoặc mật khẩu lên GitHub.

```properties
db.url=jdbc:sqlserver://localhost:1433;databaseName=TechStoreDB;encrypt=true;trustServerCertificate=true;loginTimeout=8
db.user=TEN_TAI_KHOAN_SQL_DA_CO
```

`trustServerCertificate=true` chỉ dùng cho SQL Server trên máy cá nhân với chứng chỉ tự ký. Với máy chủ từ xa, dùng chứng chỉ tin cậy và `false`. Xem [Microsoft JDBC TLS](https://learn.microsoft.com/en-us/sql/connect/jdbc/connecting-with-ssl-encryption).

Dòng lệnh hỗ trợ `TECHSTORE_DB_URL`, `TECHSTORE_DB_USER`, `TECHSTORE_DB_PASSWORD` và `start.bat --sqlserver`. Không chép mật khẩu thật vào README hoặc commit Git.

### Driver và script SQL dự phòng

Driver được tải qua HTTPS từ Maven Central và lưu tại `%USERPROFILE%\.techstore\lib`. Nếu mạng chặn tải tự động, tải [Microsoft JDBC Driver 13.2.1](https://github.com/microsoft/mssql-jdbc/releases/tag/v13.2.1), đặt `mssql-jdbc-13.2.1.jre11.jar` vào `lib/` rồi bấm kết nối lại. `scripts/download-driver.ps1` vẫn có thể dùng để tải thủ công. Không đặt nhiều phiên bản driver vào cùng classpath.

`database/TechStoreDB.sql` vẫn đi kèm để đọc và nộp thiết kế. Có thể chạy thủ công trong SSMS với **Query → SQLCMD Mode**, bằng login có quyền tạo CSDL. Script thủ công dừng khi `TechStoreDB` đã tồn tại; không tự xóa dữ liệu. Khi tạo mới, ba hóa đơn mẫu được đặt vào hôm nay và hai ngày trước. Chức năng thiết lập trong Java đọc chính script SQL được đóng gói trong JAR và chỉ chạy phần tạo bảng trên CSDL trống.

![Mô hình cơ sở dữ liệu](docs/database-model.png)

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

Trên Windows, dùng dấu `;` thay cho `:` trong classpath. Maven tải JDBC Driver và chép vào `target/lib/`; chạy kiểm thử backend mẫu và thiết lập SQL với JDBC giả lập trong giai đoạn `test`. Sau khi build bằng Maven, lệnh trên chạy JAR ở `target/`, còn các script start dùng `dist/`.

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

Nếu đã đưa dự án lên GitHub, cập nhật cùng repository sau khi chép bản sửa:

```sh
git add .
git commit -m "Tu dong thiet lap SQL Server khi mo TechStore"
git push
```

Nếu đây là repository mới, tạo repository trống rồi chạy tại thư mục `TechStore`:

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
