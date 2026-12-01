# Kiểm thử

## Kiểm thử tự động

Chạy `scripts/test.bat` trên Windows hoặc `bash scripts/test.sh` trên Linux/macOS. Test dùng thư mục tạm riêng, không mở dữ liệu mẫu của người dùng.

12 nhóm đã chạy qua trên backend mẫu:

1. Số bản ghi và tổng tiền 3 hóa đơn ban đầu.
2. Lưu bán hàng, trừ tồn và mở lại tệp, giữ nguyên đơn giá cũ khi đổi giá niêm yết.
3. Một dòng hàng không đủ tồn làm hủy toàn bộ thay đổi của giỏ.
4. Hai yêu cầu đồng thời không bán vượt tồn.
5. Từ chối giá cũ và mặt hàng đã ngừng bán.
6. Chặn trùng mã, trùng tên loại và xóa bản ghi đang được tham chiếu.
7. Từ chối ghi đè sản phẩm khi tồn đã thay đổi sau lúc mở form.
8. Giỏ rỗng, số lượng, số điện thoại, tên trống và nhập giá.
9. CSV UTF-8, dấu phẩy/nháy kép và ký tự mở đầu công thức.
10. Tệp bị sửa sai checksum bị từ chối và không bị ghi đè.
11. Một phiên mở dữ liệu mẫu; mở lại sau khi đóng hoạt động bình thường.
12. Lỗi ghi đĩa không làm áp dụng một phần thay đổi vào bộ nhớ.

Bộ kiểm thử dùng assertion rõ ràng và exit code khác 0 khi thất bại. Không cần thêm framework test qua mạng.

## Thiết lập SQL lần đầu

17 nhóm kiểm thử `vn.techstore.data.SetupTest` dùng JDBC giả lập, không kết nối SQL thật:

- Tách batch GO, bỏ SQLCMD directive được hỗ trợ, giữ nguyên chuỗi và comment.
- Chỉ lấy phần tạo bảng, view và dữ liệu từ script đóng gói.
- Tạo database chưa có và khởi tạo database trống.
- Mở database đã có, không chèn lại mẫu khi mở lần hai.
- Từ chối database có bảng chưa đầy đủ; rollback khi một batch lỗi.
- Lỗi SQL xuất hiện sau update count vẫn được phát hiện và rollback.
- Sai mật khẩu không tạo database; không ghi đè database đang tồn tại nhưng thiếu quyền.
- Chờ khóa thiết lập và phát hiện thiếu cột cần thiết.
- Kiểm tra URL, giới hạn chứng chỉ tự ký vào máy cục bộ và đọc địa chỉ tìm thấy.
- Driver JAR hỏng không thay tệp hợp lệ; nhớ kết nối không chứa mật khẩu.

Build JDK và 29 nhóm kiểm thử nói trên đã chạy qua. Các test giả lập kiểm tra luồng xử lý và lệnh được gửi; không chứng minh cú pháp và quyền trên SQL Server thực tế. Chưa xác minh PowerShell/UAC, registry, dịch vụ Windows, tải driver qua mạng trên máy người dùng hoặc giao diện desktop Windows trong môi trường tạo bản cập nhật.

## SQL Server

Code JDBC và chức năng thiết lập đã được biên dịch. **Chưa chạy integration test trên SQL Server trong môi trường tạo source** vì không có SQL Server và JDBC Driver tại đó. Test backend mẫu không chứng minh SQL Server đã hoạt động; cần chạy bước sau trên máy có SQL Server.

1. Tạo bản CSDL riêng tên `TechStoreTestDB`, thay tên TechStoreDB trong bản sao script rồi chạy trên SSMS. Không dùng CSDL thật.
2. Cài JDBC Driver, cấu hình user/password có quyền trên CSDL test.
3. Trong CMD:

```bat
set TECHSTORE_TEST_DB_URL=jdbc:sqlserver://localhost:1433;databaseName=TechStoreTestDB;encrypt=true;trustServerCertificate=true;loginTimeout=8
set TECHSTORE_DB_USER=TAI_KHOAN_TEST
set TECHSTORE_DB_PASSWORD=MAT_KHAU_TEST
scripts\test-sqlserver.bat
```

`trustServerCertificate=true` trong ví dụ chỉ phục vụ SQL Server cục bộ với chứng chỉ tự ký. Test từ chối URL không trỏ tới TechStoreTestDB. Nó tạo các bản ghi tạm có hậu tố riêng, thử checkout và rollback khi thiếu tồn, rồi dọn các bản ghi đó. Cần quyền xóa fixture trong CSDL test.

Sau đó kiểm tra hai cửa sổ kết nối SQL Server: cùng bán 5 đơn vị SP006 khi tồn là 7. Chỉ một hóa đơn được chấp nhận; tồn còn 2. Nếu dùng CSDL mẫu cũ, kiểm tra tồn trước thao tác vì các lần thử trước có thể đã thay đổi dữ liệu.

## Giao diện và in

Các ảnh trong `docs/screenshots` là ảnh render các component Swing thật bằng dữ liệu mẫu. Chúng dùng để rà bố cục, không phải ảnh mockup HTML. Môi trường tạo source không mở được cửa sổ desktop hệ điều hành; chưa xác minh nhấp chuột toàn bộ luồng trên Windows và chưa in ra máy in thật.

Checklist khi chạy trên máy nộp bài:

- Mở `start.bat`, chọn instance SQL, nhập login có thật và thiết lập; mở lại kiểm tra không nhân đôi dữ liệu mẫu.
- Nếu cần bật TCP, kiểm tra địa chỉ/cổng được tìm lại sau khi dùng nút chuẩn bị SQL; công cụ không được đổi tài khoản hoặc dữ liệu.
- Tạo khách và sản phẩm mới, đóng rồi mở lại để kiểm tra lưu dữ liệu.
- Tìm kiếm không dấu, sắp xếp cột giá/tồn, đổi loại và trạng thái lọc.
- Bán cùng một mã hai lần trong giỏ và sửa số lượng; thử vượt tồn.
- Thanh toán, kiểm tra số hóa đơn tăng và tồn giảm đúng.
- Đổi giá sản phẩm; mở lại hóa đơn cũ để đối chiếu đơn giá.
- Xuất CSV rồi mở bằng Excel; thử in chứng từ hoặc chọn máy in PDF của hệ thống.
- Lọc báo cáo qua hai tháng và thử ngày sai như 31/02 để kiểm tra thông báo.
