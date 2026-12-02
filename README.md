# ATM-JAVA — Mô phỏng Máy ATM Tự động

Ứng dụng mô phỏng máy ATM (phong cách Vietcombank) được xây dựng bằng **Java Swing + Đa tuyến (Concurrency) + Java I/O + MySQL JDBC**, vận dụng đầy đủ 9 chương học phần Lập trình Java.

---

## 1. Bảng đối chiếu 9 chương học phần vào dự án

| Học phần | Kiến thức áp dụng | Vị trí mã nguồn chính |
| :--- | :--- | :--- |
| **Mở đầu & Chương 1, 2, 3** *(OOP & Cấu trúc Java)* | Đóng gói, kế thừa (`extends`), đa hình (`@Override displayInfo()`), cấu trúc lớp thực thể | `src/model/`: `Account`, `CheckingAccount`, `SavingsAccount`, `AtmVault`, `Transaction`, `DispenseResult` |
| **Chương 4** *(Interface & Package)* | Tổ chức mã nguồn theo 7 package độc lập; giao tiếp qua Interface | `src/service/IAtmService.java`, `src/dao/IAccountDAO.java`, `ITransactionDAO.java`, `IAtmVaultDAO.java`, `src/io/IReceiptExporter.java` |
| **Chương 5** *(Exception)* | Định nghĩa bộ ngoại lệ nghiệp vụ và xử lý `try-catch-finally`, hiển thị thông báo trên UI | `src/exception/`: `InvalidAmountException`, `InsufficientBalanceException`, `InsufficientCashException`, `AccountNotFoundException`, `InvalidPinException`, `CardLockedException`, `TransactionFailedException`, `ConcurrencyLockException` |
| **Chương 6** *(Lập trình giao diện)* | Java Swing `CardLayout` chuyển màn hình, bàn phím số mô phỏng, bảng điều khiển Admin & Monitor | `src/ui/`: `ATMApplication`, `AdminMonitorPanel`, `AtmHardwarePanel`, `VietcombankTheme` |
| **Chương 7** *(Lập trình đa tuyến)* | `ReentrantLock`, `tryLock(timeout)` và **Lock Ordering** tránh Deadlock; `synchronized` ghi log; `ExecutorService` | `src/service/TransactionLockManager.java`, `ATMService.java`, `AccountService.java`, `src/thread/ConcurrentTransactionSimulator.java`, `src/io/SystemLogger.java` |
| **Chương 8** *(Luồng vào ra I/O)* | `FileInputStream` + `Properties` đọc cấu hình; `BufferedWriter` / `PrintWriter` xuất biên lai `.txt` & ghi log; `BufferedReader` đọc biên lai | `atm.properties`, `src/io/`: `ConfigLoader`, `ReceiptExporterImpl`, `SystemLogger` |
| **Chương 9** *(Lập trình CSDL JDBC)* | Kết nối MySQL qua JDBC, tự động `CREATE DATABASE` / `CREATE TABLE` khi chạy trên máy mới, `PreparedStatement`, SQL Transaction `commit()` / `rollback()` & `FOR UPDATE` | `database/init_atm.sql`, `src/dao/`: `DatabaseManager`, `AccountDAOImpl`, `TransactionDAOImpl`, `AtmVaultDAOImpl` |

---

## 2. Cấu trúc thư mục

```text
ATM-JAVA-main/
├── atm.properties                  # Cấu hình máy ATM & thông tin kết nối MySQL
├── database/init_atm.sql           # Script SQL tham khảo (tự chạy trong Java)
├── lib/mysql-connector-j-9.2.0.jar # Thư viện MySQL JDBC Driver
└── src/
    ├── dao/                        # Kết nối MySQL & truy xuất dữ liệu (CRUD, Transaction)
    ├── exception/                  # Bộ ngoại lệ nghiệp vụ tùy chỉnh
    ├── io/                         # Đọc cấu hình, xuất biên lai .txt, ghi system.log
    ├── model/                      # Các lớp thực thể & thuật toán chia tờ tiền ATM
    ├── service/                    # Nghiệp vụ & đồng bộ ReentrantLock / Lock Ordering
    ├── thread/                     # Chương trình kiểm thử đa luồng & chống Deadlock
    ├── ui/                         # Giao diện Desktop Swing & màn hình Admin/Monitor
    └── TestDatabaseAndIO.java      # Chương trình kiểm thử độc lập tầng DB & I/O
```

---

## 3. Chức năng chính & Hướng dẫn chạy chương trình

### Các chức năng đã hoàn thành
* **Khách hàng (Kiosk ATM):** Đăng nhập bằng số tài khoản & mã PIN (tự động khóa thẻ nếu nhập sai 3 lần liên tiếp), Rút tiền mặt (thuật toán quay lui chia mệnh giá 500k/200k/100k/50k), Nạp tiền mặt theo mệnh giá vào tài khoản, Chuyển khoản nội bộ (Lock Ordering + SQL Transaction), Vấn tin số dư, Xem sao kê, Đổi mã PIN và Xuất/Đọc biên lai `.txt`.
* **Quản trị viên (Admin / Monitor):** Quản lý thẻ & mã PIN (mở thẻ mới, khóa/mở khóa thẻ, cấp lại PIN, xóa thẻ), theo dõi tồn quỹ 4 mệnh giá và nạp thêm tiền mặt vào két ATM, kích hoạt kiểm thử 10 luồng rút tiền đồng thời và 10 luồng chuyển khoản chéo chống Deadlock.

### Yêu cầu
* **Java JDK 11+** (đã kiểm tra tốt trên JDK 26).
* **MySQL Server** đang chạy (mặc định `127.0.0.1:3306`, user `root`, password `root` — chỉnh sửa trong `atm.properties` nếu máy bạn đặt khác).

> **Lưu ý khi chạy trên máy mới:** Không cần tạo bảng thủ công. Khi chạy ứng dụng lần đầu, `DatabaseManager.initDatabase()` sẽ tự động tạo cơ sở dữ liệu `atm_db`, tạo 3 bảng (`accounts`, `transactions`, `atm_vault`), và nạp sẵn 4 tài khoản mẫu (`1001`–`1004`) cùng `85,000,000 VND` trong két ATM. Nếu máy chưa bật MySQL, giao diện sẽ hỏi để chuyển sang **Chế độ mô phỏng Offline**.

### Biên dịch & chạy bằng Terminal (tại thư mục `ATM-JAVA-main`)

```bash
# 1. Biên dịch toàn bộ dự án
mkdir -p bin
javac -encoding UTF-8 -d bin -cp "lib/mysql-connector-j-9.2.0.jar" src/*.java src/*/*.java

# 2. Chạy ứng dụng Desktop ATM (kết nối MySQL)
java -cp "bin:lib/mysql-connector-j-9.2.0.jar" ui.ATMApplication

# (Tùy chọn) Chạy chế độ mô phỏng Offline không cần MySQL:
java -cp "bin:lib/mysql-connector-j-9.2.0.jar" ui.ATMApplication --demo

# 3. Chạy kiểm thử đa luồng & chống Deadlock (Console):
java -cp "bin:lib/mysql-connector-j-9.2.0.jar" thread.ConcurrentTransactionSimulator

# 4. Chạy kiểm thử Database MySQL & I/O Streams (Console):
java -cp "bin:lib/mysql-connector-j-9.2.0.jar" TestDatabaseAndIO
```
*(Trên Windows CMD/PowerShell, thay dấu `:` trong `-cp` thành `;`, ví dụ `"bin;lib/mysql-connector-j-9.2.0.jar"`).*

### Tài khoản mẫu mặc định
| Số tài khoản | Chủ tài khoản | Loại TK | Mã PIN | Số dư khởi tạo |
| :---: | :--- | :---: | :---: | ---: |
| `1001` | Nguyen Van A | Checking | `1234` | 15,000,000 VND |
| `1002` | Tran Thi B | Savings | `1234` | 20,000,000 VND |
| `1003` | Le Hoang C | Checking | `5678` | 8,500,000 VND |
| `1004` | Pham Minh D | Savings | `9999` | 12,000,000 VND |
