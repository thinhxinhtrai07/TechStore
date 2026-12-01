:ON ERROR EXIT
-- TECHSTORE - CSDL quan ly cua hang phu kien may tinh
-- Chay toan bo tep bang SQL Server Management Studio (SSMS).
-- Tep khong xoa hay ghi de CSDL da ton tai.
USE master;
GO
IF DB_ID(N'TechStoreDB') IS NOT NULL
BEGIN
    THROW 50000, N'TechStoreDB da ton tai. Hay dung CSDL moi hoac doi ten trong tep.', 1;
END;
GO
IF DB_ID(N'TechStoreDB') IS NULL
    CREATE DATABASE TechStoreDB;
GO
USE TechStoreDB;
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO
CREATE TABLE dbo.LoaiSanPham (
    MaLoai INT IDENTITY(1,1) NOT NULL,
    TenLoai NVARCHAR(100) NOT NULL,
    MoTa NVARCHAR(255) NULL,
    CONSTRAINT PK_LoaiSanPham PRIMARY KEY (MaLoai),
    CONSTRAINT UQ_LoaiSanPham_TenLoai UNIQUE (TenLoai),
    CONSTRAINT CK_LoaiSanPham_TenLoai
        CHECK (LEN(LTRIM(RTRIM(TenLoai))) > 0)
);
GO

CREATE TABLE dbo.SanPham (
    MaSP VARCHAR(20) NOT NULL,
    MaLoai INT NOT NULL,
    TenSP NVARCHAR(150) NOT NULL,
    DonViTinh NVARCHAR(20) NOT NULL
        CONSTRAINT DF_SanPham_DonViTinh DEFAULT N'Cái',
    GiaBan DECIMAL(18,2) NOT NULL,
    SoLuongTon INT NOT NULL
        CONSTRAINT DF_SanPham_SoLuongTon DEFAULT 0,
    BaoHanhThang SMALLINT NOT NULL
        CONSTRAINT DF_SanPham_BaoHanh DEFAULT 0,
    DangKinhDoanh BIT NOT NULL
        CONSTRAINT DF_SanPham_TrangThai DEFAULT 1,
    CONSTRAINT PK_SanPham PRIMARY KEY (MaSP),
    CONSTRAINT FK_SanPham_LoaiSanPham FOREIGN KEY (MaLoai)
        REFERENCES dbo.LoaiSanPham(MaLoai),
    CONSTRAINT CK_SanPham_MaSP
        CHECK (LEN(LTRIM(RTRIM(MaSP))) > 0),
    CONSTRAINT CK_SanPham_TenSP
        CHECK (LEN(LTRIM(RTRIM(TenSP))) > 0),
    CONSTRAINT CK_SanPham_DonViTinh
        CHECK (LEN(LTRIM(RTRIM(DonViTinh))) > 0),
    CONSTRAINT CK_SanPham_GiaBan CHECK (GiaBan >= 0),
    CONSTRAINT CK_SanPham_SoLuongTon CHECK (SoLuongTon >= 0),
    CONSTRAINT CK_SanPham_BaoHanh
        CHECK (BaoHanhThang BETWEEN 0 AND 120)
);
GO

CREATE TABLE dbo.KhachHang (
    MaKH INT IDENTITY(1,1) NOT NULL,
    TenKH NVARCHAR(100) NOT NULL,
    SoDienThoai VARCHAR(15) NULL,
    DiaChi NVARCHAR(255) NULL,
    NgayTao DATETIME2(0) NOT NULL
        CONSTRAINT DF_KhachHang_NgayTao DEFAULT SYSDATETIME(),
    CONSTRAINT PK_KhachHang PRIMARY KEY (MaKH),
    CONSTRAINT CK_KhachHang_TenKH
        CHECK (LEN(LTRIM(RTRIM(TenKH))) > 0),
    CONSTRAINT CK_KhachHang_SoDienThoai CHECK (
        SoDienThoai IS NULL OR (
            LEN(SoDienThoai) BETWEEN 10 AND 11
            AND DATALENGTH(SoDienThoai) = LEN(SoDienThoai)
            AND SoDienThoai COLLATE Latin1_General_100_BIN2
                NOT LIKE '%[^0-9]%'
        )
    )
);
GO

CREATE TABLE dbo.HoaDon (
    MaHD INT IDENTITY(1,1) NOT NULL,
    MaKH INT NOT NULL,
    NgayLap DATETIME2(0) NOT NULL
        CONSTRAINT DF_HoaDon_NgayLap DEFAULT SYSDATETIME(),
    GhiChu NVARCHAR(255) NULL,
    CONSTRAINT PK_HoaDon PRIMARY KEY (MaHD),
    CONSTRAINT FK_HoaDon_KhachHang FOREIGN KEY (MaKH)
        REFERENCES dbo.KhachHang(MaKH)
);
GO

CREATE TABLE dbo.ChiTietHoaDon (
    MaHD INT NOT NULL,
    MaSP VARCHAR(20) NOT NULL,
    SoLuong INT NOT NULL,
    DonGia DECIMAL(18,2) NOT NULL,
    ThanhTien AS
        CAST(SoLuong * DonGia AS DECIMAL(28,2)) PERSISTED,
    CONSTRAINT PK_ChiTietHoaDon PRIMARY KEY (MaHD, MaSP),
    CONSTRAINT FK_ChiTietHoaDon_HoaDon FOREIGN KEY (MaHD)
        REFERENCES dbo.HoaDon(MaHD),
    CONSTRAINT FK_ChiTietHoaDon_SanPham FOREIGN KEY (MaSP)
        REFERENCES dbo.SanPham(MaSP),
    CONSTRAINT CK_ChiTietHoaDon_SoLuong CHECK (SoLuong > 0),
    CONSTRAINT CK_ChiTietHoaDon_DonGia CHECK (DonGia >= 0)
);
GO
CREATE INDEX IX_SanPham_MaLoai ON dbo.SanPham(MaLoai);
CREATE INDEX IX_HoaDon_MaKH ON dbo.HoaDon(MaKH);
CREATE INDEX IX_HoaDon_NgayLap ON dbo.HoaDon(NgayLap);
CREATE INDEX IX_ChiTietHoaDon_MaSP ON dbo.ChiTietHoaDon(MaSP);
GO
CREATE VIEW dbo.vw_TongTienHoaDon
AS
SELECT h.MaHD, h.NgayLap, h.MaKH, k.TenKH,
       COALESCE(SUM(c.ThanhTien), 0) AS TongTien
FROM dbo.HoaDon AS h
JOIN dbo.KhachHang AS k ON k.MaKH = h.MaKH
LEFT JOIN dbo.ChiTietHoaDon AS c ON c.MaHD = h.MaHD
GROUP BY h.MaHD, h.NgayLap, h.MaKH, k.TenKH;
GO
-- Du lieu minh hoa cho bai tap, khong phai giao dich thuc.
SET XACT_ABORT ON;
GO
BEGIN TRY
    BEGIN TRANSACTION;

    INSERT dbo.LoaiSanPham(TenLoai, MoTa) VALUES
        (N'Chuột', N'Chuột máy tính'),
        (N'Bàn phím', N'Bàn phím máy tính'),
        (N'Tai nghe', N'Tai nghe có dây và không dây');

    -- So luong ton truoc khi ban cac hoa don mau.
    INSERT dbo.SanPham
        (MaSP, MaLoai, TenSP, GiaBan, SoLuongTon, BaoHanhThang)
    VALUES
        ('SP001', 1, N'Chuột có dây M100', 150000, 20, 12),
        ('SP002', 1, N'Chuột không dây M200', 250000, 15, 12),
        ('SP003', 2, N'Bàn phím văn phòng K100', 200000, 18, 12),
        ('SP004', 2, N'Bàn phím cơ K200', 650000, 10, 24),
        ('SP005', 3, N'Tai nghe có dây H100', 300000, 12, 12),
        ('SP006', 3, N'Tai nghe không dây H200', 750000, 8, 24);

    INSERT dbo.KhachHang(TenKH, SoDienThoai, DiaChi) VALUES
        (N'Khách hàng mẫu A', '0900000001', N'Hà Nội'),
        (N'Khách hàng mẫu B', '0900000002', N'Hà Nội'),
        (N'Khách lẻ', NULL, NULL);

    INSERT dbo.HoaDon(MaKH, NgayLap, GhiChu) VALUES
        (1, DATEADD(DAY, -2, SYSDATETIME()), N'Hóa đơn mẫu 1'),
        (2, DATEADD(DAY, -1, SYSDATETIME()), N'Hóa đơn mẫu 2'),
        (3, SYSDATETIME(), N'Hóa đơn mẫu 3');

    INSERT dbo.ChiTietHoaDon(MaHD, MaSP, SoLuong, DonGia) VALUES
        (1, 'SP001', 2, 150000),
        (1, 'SP003', 1, 200000),
        (2, 'SP004', 1, 650000),
        (2, 'SP005', 1, 300000),
        (3, 'SP002', 1, 250000),
        (3, 'SP006', 1, 750000);

    -- Tru ton theo cac dong hang da them trong cung giao dich.
    ;WITH DaBan AS (
        SELECT MaSP, SUM(SoLuong) AS TongSoLuong
        FROM dbo.ChiTietHoaDon
        GROUP BY MaSP
    )
    UPDATE s
    SET s.SoLuongTon = s.SoLuongTon - b.TongSoLuong
    FROM dbo.SanPham AS s
    JOIN DaBan AS b ON b.MaSP = s.MaSP;

    -- Doi chieu tu dong du lieu mau; sai thi huy giao dich.
    IF (SELECT COUNT(*) FROM dbo.LoaiSanPham) <> 3
       OR (SELECT COUNT(*) FROM dbo.SanPham) <> 6
       OR (SELECT COUNT(*) FROM dbo.KhachHang) <> 3
       OR (SELECT COUNT(*) FROM dbo.HoaDon) <> 3
       OR (SELECT COUNT(*) FROM dbo.ChiTietHoaDon) <> 6
       OR (SELECT SUM(TongTien) FROM dbo.vw_TongTienHoaDon) <> 2450000
       OR (SELECT SUM(SoLuongTon) FROM dbo.SanPham) <> 76
    BEGIN
        THROW 50001, N'Du lieu mau khong khop ket qua mong doi.', 1;
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
-- 1. Danh sach san pham va loai.
SELECT s.MaSP, s.TenSP, l.TenLoai, s.GiaBan, s.SoLuongTon
FROM dbo.SanPham AS s
JOIN dbo.LoaiSanPham AS l ON l.MaLoai = s.MaLoai
ORDER BY s.MaSP;

-- 2. Tong tien tung hoa don: 500000; 950000; 1000000 VND.
SELECT MaHD, NgayLap, TenKH, TongTien
FROM dbo.vw_TongTienHoaDon ORDER BY MaHD;

-- 3. Chi tiet hoa don so 1.
SELECT c.MaHD, s.TenSP, c.SoLuong, c.DonGia, c.ThanhTien
FROM dbo.ChiTietHoaDon AS c
JOIN dbo.SanPham AS s ON s.MaSP = c.MaSP
WHERE c.MaHD = 1;

-- 4. Tim san pham theo ten (Java thay bang tham so ?).
SELECT MaSP, TenSP, GiaBan, SoLuongTon
FROM dbo.SanPham
WHERE TenSP LIKE N'%Chuột%' AND DangKinhDoanh = 1;

-- 5. Doanh thu theo ngay: chi tinh cac hoa don da luu.
SELECT CAST(NgayLap AS DATE) AS Ngay, SUM(TongTien) AS DoanhThu
FROM dbo.vw_TongTienHoaDon
GROUP BY CAST(NgayLap AS DATE)
ORDER BY Ngay;
GO
