# Kịch bản demo TechStore

## Giới thiệu đề tài

TechStore giải quyết việc quản lý phụ kiện máy tính, bán hàng và theo dõi hóa đơn tại một cửa hàng. Giao diện dùng Java Swing; CSDL chính là SQL Server. Năm bảng và quan hệ được trình bày trong `docs/database-model.png` và `database/TechStoreDB.sql`.

## Trình diễn khoảng 5 phút

1. Mở Tổng quan, giới thiệu doanh thu hôm nay, biểu đồ 7 ngày và nhóm hàng tồn thấp.
2. Vào Loại sản phẩm, thêm nhóm **Cáp kết nối**. Sang Sản phẩm, thêm **CAP001 — Cáp USB-C**, giá **80000**, tồn **10**, bảo hành **6** tháng. Tìm bằng từ không dấu `cap`.
3. Sang Khách hàng, tạo khách mới có số điện thoại 10 chữ số. Có thể dùng dữ liệu minh họa, không dùng thông tin cá nhân thật.
4. Vào Bán hàng, thêm 2 CAP001 và 1 SP001. Chọn khách vừa tạo. Tổng tiền phải là **310.000 đồng** nếu SP001 vẫn có giá 150.000.
5. Thử sửa số lượng CAP001 thành 11, giải thích vì sao hệ thống từ chối. Sửa lại thành 2 rồi thanh toán.
6. Mở chứng từ vừa tạo. Kiểm tra tồn CAP001 còn 8; hóa đơn có đúng 2 dòng, tổng 310.000.
7. Đổi giá CAP001 thành 90000, mở lại hóa đơn cũ để thấy đơn giá bán vẫn là 80000.
8. Sang Báo cáo, chọn khoảng ngày chứa hóa đơn, xem doanh thu và mặt hàng đã bán. Xuất CSV.

## Điểm giải thích khi được hỏi

- HoaDon và SanPham có quan hệ nhiều nhiều, tách bằng ChiTietHoaDon với khóa ghép `(MaHD, MaSP)`.
- Mỗi SKU xuất hiện một dòng trong giỏ; mua thêm cộng số lượng.
- `CHECK`, `NOT NULL`, `UNIQUE`, `DEFAULT` và khóa ngoại kiểm soát giá trị và quan hệ trên SQL Server.
- `BigDecimal` dùng cho số tiền; tổng hóa đơn lấy từ các dòng chi tiết.
- Cập nhật tồn có điều kiện và transaction giải quyết trường hợp bán đồng thời hoặc lỗi giữa chừng.
- Sửa sản phẩm kiểm tra bản ghi cũ để không vô tình ghi đè tồn mới.
- Chế độ dữ liệu mẫu chạy được độc lập, nhưng khi trình bày kết nối CSDL cần chọn SQL Server và cấu hình máy chủ thật.

Các giới hạn như chưa có phân quyền, nhập hàng và đổi trả là phạm vi hiện tại của mô hình, không được trình bày như chức năng đã có.
