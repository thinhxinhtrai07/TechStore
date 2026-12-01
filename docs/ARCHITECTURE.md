# Kiến trúc TechStore

## Các lớp chính

Ứng dụng là desktop Java Swing. Swing chỉ đọc, hiển thị và thu thập dữ liệu nhập. Những thao tác truy cập đĩa hoặc SQL Server chạy bằng `SwingWorker` trong `UiTask`, vì vậy luồng giao diện không phải chờ JDBC. Trong khi ghi, cửa sổ tiến trình khóa thao tác để tránh nhấn thanh toán nhiều lần.

`Store` là ranh giới truy cập dữ liệu. `JdbcStore` làm việc trực tiếp với 5 bảng trong SQL Server. `DemoStore` thực hiện cùng các thao tác cho phiên dữ liệu mẫu, để người xem source có thể thử mà không cần cài một máy chủ CSDL.

Các `record` trong `Models` là giá trị bất biến. `Snapshot` trả về bản sao danh sách; form sửa sản phẩm giữ lại bản ghi gốc làm điều kiện kiểm tra khi lưu. `Validation` được cả hai backend gọi, không chỉ kiểm tra ở form. Tiền dùng `BigDecimal`, không dùng `double`; chỉ biểu đồ chuyển sang double khi tính chiều cao cột.

## Thiết lập lần đầu

`WelcomeFrame` thu thập máy chủ, tên database và login đã tồn tại. `SqlServerDiscovery` đọc registry Windows để tìm instance/cổng; không thay cấu hình. Nút chuẩn bị cục bộ riêng gọi `LocalSqlPreparation` và script PowerShell sau xác nhận, yêu cầu UAC. Script chỉ khởi động dịch vụ và bật TCP loopback nếu TCP đang tắt; không đổi xác thực hoặc tạo login.

`JdbcDriverLoader` dùng driver đã có trên classpath hoặc trong thư mục lib/cache; nếu thiếu, tải bản ghim từ HTTPS Maven Central, kiểm tra cấu trúc JAR rồi thay tệp bằng atomic move. Driver được nạp bằng classloader riêng và đăng ký qua một Driver bridge để DriverManager gọi được ngay trong cùng phiên. Không cần khởi động lại sau khi tải.

`SqlSetup` mở CSDL đích trước. Chỉ khi SQL trả lỗi 4060 mới kiểm tra master và tạo database còn thiếu; CREATE DATABASE nằm ngoài transaction. Trên CSDL đích, dùng application lock để tránh hai phiên khởi tạo đồng thời. CSDL có đủ 5 bảng/cột được mở nguyên trạng; có cấu trúc dở dang sẽ bị từ chối. Với CSDL trống, chạy phần DDL/seed của `TechStoreDB.sql` trong transaction và rollback nếu lỗi. `SqlScript` tách GO ngoài chuỗi/comment; script được Build.java và Maven nhúng vào JAR. Dữ liệu mẫu chỉ được thêm khi khởi tạo cấu trúc mới.

Ứng dụng chỉ nhớ endpoint và tên login tại hồ sơ người dùng. Mật khẩu không được hàm nhớ kết nối ghi xuống đĩa. Công cụ không tự tạo hoặc đặt lại tài khoản SQL Server.

## Giao dịch bán hàng SQL Server

1. Từ chối giỏ rỗng, sản phẩm trùng dòng, số lượng không dương, giá âm hoặc ghi chú quá giới hạn.
2. Mở connection riêng và tắt auto commit.
3. Xử lý SKU theo thứ tự cố định để giảm nguy cơ deadlock.
4. Cập nhật tồn có điều kiện `SoLuongTon >= soLuong`, `DangKinhDoanh = 1`, `GiaBan = giaTrongGio`. Nếu không đúng một dòng được cập nhật thì rollback toàn bộ.
5. Tạo đầu hóa đơn, lấy ID bằng generated keys của chính statement, thêm toàn bộ dòng chi tiết.
6. Commit. Bất kỳ lỗi nào trước khi commit đều gọi rollback; connection và statements được đóng bằng try-with-resources.

Không có thao tác đọc tồn rồi trừ tồn không điều kiện. Hai người bán đồng thời cùng một mã phải tranh chấp khóa cập nhật của bản ghi trên SQL Server; người đến sau vẫn phải thỏa điều kiện tồn. Đơn giá ghi xuống chi tiết là giá đã được đối chiếu trong giao dịch.

Nếu mất kết nối đúng lúc commit, trạng thái xác nhận có thể không rõ. Phần mềm không tự gửi lại thanh toán. Người dùng cần tải lại và kiểm tra danh sách hóa đơn trước khi bán lại. Hóa đơn đã được báo lưu thành công sẽ xóa giỏ trước khi thực hiện bước tải lại tiếp theo.

## Chỉnh sửa và xóa

Sửa sản phẩm dùng optimistic concurrency: điều kiện UPDATE gồm các giá trị của bản ghi lúc mở form, kể cả tồn kho. Nếu sản phẩm đã thay đổi thì không ghi đè bản mới bằng dữ liệu cũ. Mã sản phẩm không đổi sau khi tạo.

Khóa ngoại trên SQL Server chặn xóa loại đang có sản phẩm, khách đã có hóa đơn hoặc sản phẩm đã bán. Backend mẫu cũng kiểm tra các quan hệ này. Muốn ngừng bán mặt hàng có lịch sử thì cập nhật `DangKinhDoanh = 0`.

Hóa đơn đã lưu không có chức năng sửa hoặc xóa, nên không phát sinh nghiệp vụ hoàn kho chưa được thiết kế. Thay đổi tên khách hoặc tên sản phẩm hiển thị theo thông tin hiện tại của bảng danh mục; chỉ đơn giá và số lượng được chụp lại ở từng dòng hóa đơn, đúng mô hình CSDL ban đầu.

## Dữ liệu mẫu

DemoStore dùng tệp `.tsdb` riêng, không giả lập kết nối SQL Server. Format nhị phân có magic, version, giới hạn số bản ghi và CRC32. Tệp không chứa Java object serialization. Khi ghi, tạo tệp tạm, flush xuống đĩa rồi thay thế; ưu tiên atomic move nếu hệ thống tệp hỗ trợ. Khi ghi lỗi, trạng thái trong bộ nhớ không được thay đổi.

File lock giới hạn một tiến trình dùng một tệp mẫu. Các phương thức được đồng bộ để kiểm thử hai yêu cầu đồng thời. Tệp hỏng bị từ chối và giữ nguyên, không tự khởi tạo đè lên dữ liệu đang có. Đây là backend phục vụ chạy thử một máy, không thay thế SQL Server cho nhiều máy bán hàng.

## Báo cáo và giới hạn quy mô

Mỗi lần làm mới, JdbcStore đọc 5 bảng trong một transaction serializable để tạo snapshot nhất quán. Tra cứu và báo cáo chạy trên snapshot này; F5 lấy dữ liệu mới từ máy chủ. Các bộ lọc tiếng Việt dùng chuẩn hóa Unicode và bỏ dấu cho phần tìm kiếm trên máy.

Ứng dụng chủ đích phục vụ đồ án và dữ liệu cửa hàng nhỏ. Toàn bộ dữ liệu được tải lên bộ nhớ, chưa có phân trang phía SQL Server. Khi số hóa đơn tăng lớn, có thể chuyển truy vấn báo cáo và tìm kiếm sang SQL, bổ sung phân trang và cache trước khi triển khai rộng.

Không có cơ chế đăng nhập và phân quyền ứng dụng vì mô hình hiện tại không có bảng tài khoản. SQL Server vẫn xác thực bằng login được cấu hình. Kết nối chỉ hỗ trợ SQL Server Authentication trong giao diện hiện tại.
