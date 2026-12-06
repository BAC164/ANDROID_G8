# Phần của TV3: Dashboard, Thống kê, Tìm kiếm, Xuất CSV

Thư mục này có cùng cấu trúc với `app/` của project. Chép đè vào project (không trùng file của ai), tạo nhánh `feature/stats` rồi mở PR vào `develop`.

## 1. Danh sách file và task

| Task | File |
|---|---|
| T3.1 Thử nghiệm biểu đồ | Cấu hình biểu đồ nằm sẵn trong `StatsFragment` (`setupPieChart`, `setupBarChart`) |
| T3.2 StatsDao | `data/dao/StatsDao.java`, `data/model/CategoryTotal.java`, `data/model/MonthTotal.java`, `data/repository/StatsRepository.java`, test `androidTest/.../StatsDaoTest.java` |
| T3.3 PeriodUtils + bộ chọn kỳ | `util/PeriodUtils.java`, `ui/stats/PeriodSelectorView.java`, `layout/view_period_selector.xml`, test `test/.../PeriodUtilsTest.java` |
| T3.4 Dashboard | `ui/home/HomeFragment.java`, `ui/home/HomeViewModel.java`, `layout/fragment_home.xml` |
| T3.5 Biểu đồ tròn | `ui/stats/StatsFragment.java`, `ui/stats/CategoryLegendAdapter.java`, `layout/item_legend.xml` |
| T3.6 Biểu đồ cột | `ui/stats/StatsFragment.java` (`renderBars`), `util/StatsMath.fillBuckets` |
| T3.7 Nhận xét nhanh | `ui/stats/StatsViewModel.java` (`Insights`), `util/StatsMath.java` |
| T3.8 Tìm kiếm và lọc | `ui/search/SearchFragment.java`, `SearchViewModel.java`, `FilterBottomSheet.java`, `SearchFilter.java`, `layout/fragment_search.xml`, `layout/bottomsheet_filter.xml` |
| T3.9 Xuất CSV | `util/CsvExporter.java` + nút "Xuất CSV" trên màn Tìm kiếm |
| T3.10 Dữ liệu demo, hiệu năng | `util/DemoDataGenerator.java` (nhấn giữ chữ "Tổng quan" ở bản debug) |
| T3.11 Báo cáo | File Word `Chuong_Thong_ke_va_bao_cao_TV3.docx` gửi kèm |

Tài nguyên: `navigation/nav_stats.xml`, `values/strings_stats.xml`, `values/colors_stats.xml`, `values-night/colors_stats.xml`, `drawable/ic_stats_*.xml`, `drawable/bg_stats_dot.xml`.

So với danh sách trong kế hoạch có thêm 3 file nhỏ, đều thuộc TV3: `SearchFilter` (đối tượng bộ lọc), `StatsMath` (phép tính thuần, test được không cần emulator), `DemoDataGenerator` (T3.10).

## 2. Việc cần báo người khác (PR nhỏ, nhãn `shared-file`)

**TV1, `nav_main.xml`:** thêm `<include app:graph="@navigation/nav_stats" />`.

**TV1, `menu_bottom_nav.xml`:** id của tab Tổng quan phải là `@id/homeFragment`, tab Thống kê phải là `@id/statsFragment`, để NavigationUI tự điều hướng.

**TV1, `build.gradle`:** cần có sẵn các thư viện sau (đều đã có trong T1.2):
`androidx.room`, `androidx.navigation:navigation-fragment` và `navigation-ui`, `com.google.android.material:material` (1.9 trở lên), `com.github.PhilJay:MPAndroidChart:v3.1.0` (repo JitPack), `androidx.activity` (1.7 trở lên, cho `CreateDocument(mimeType)`), `viewBinding true`.
Để chạy `StatsDaoTest` cần thêm `androidTestImplementation "androidx.test.ext:junit"` và `"androidx.test:core"`.

## 3. Mã của người khác mà phần này đang gọi (theo hợp đồng A.1 – A.4)

Nếu tên thật khác, chỉ cần sửa đúng chỗ ghi ở cột cuối.

| Gọi tới | Chủ | Giả định | Sửa ở đâu nếu khác |
|---|---|---|---|
| `Constants.TYPE_EXPENSE = 0`, `TYPE_INCOME = 1` | TV1 | Theo A.1 | `StatsDao` đang viết cứng `t.type = 1` / `= 0` trong `CASE WHEN` |
| Cột `categories.isSystem`, `categories.colorCode`, `categories.iconName`, `wallets.initialBalance` | TV1 | Theo bảng CSDL và A.1 | Các `@Query` trong `StatsDao` |
| `TransactionDetail` (`@Embedded transaction`, `categoryName`, `categoryIcon`, `categoryColor`, `walletName`) | TV1 | Theo mục 6.1 | Không cần sửa nếu giữ nguyên |
| `AppDatabase.getInstance(ctx).statsDao()` | TV1 | Đã khai báo sẵn ở Sprint 0 | `StatsRepository` |
| `AppExecutors.diskIO()` | TV1 | Trả về `Executor` | `StatsRepository`, `DemoDataGenerator` |
| `TransactionAdapter()` + `submitList(List<TransactionDetail>)` | TV1 | Cổng G4 | `HomeFragment`, `SearchFragment` |
| `TransactionDao.insert(TransactionEntity)` | TV1 | Theo mục 6.3 | `DemoDataGenerator` |
| `CurrencyFormatter.format(long)` → `"1.250.000 ₫"` | TV4 | Hàm tĩnh | `HomeFragment`, `StatsFragment`, `CategoryLegendAdapter`, `SearchFragment` |
| `WalletDao.insert`, `CategoryDao.insert` trả `long` | TV2 | Chỉ dùng trong `StatsDaoTest` | 3 hàm `wallet()`, `category()`, `tx()` đầu file test |

Trong lúc chờ (quy tắc "khi bị chặn" ở mục F), có thể tạo stub `CurrencyFormatter.format(long v) { return String.format("%,d ₫", v).replace(',', '.'); }` và một `TransactionAdapter` tạm.

## 4. Các hàm TV3 cung cấp cho người khác

```java
// Hợp đồng A.4
LiveData<Long> StatsRepository.sumByType(int type, long from, long to);
LiveData<List<CategoryTotal>> StatsRepository.sumByCategory(int type, long from, long to);

// Dùng thêm được
PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis())  // khoảng tháng hiện tại [from, to]
PeriodUtils.label(type, range)                                // "Tháng 11/2026"
LiveData<Long> StatsRepository.totalBalance();                // tổng tài sản
```

TV4 (ngân sách) có thể dùng `PeriodUtils.of(MONTH, …)` để lấy khoảng tháng, khỏi viết lại.

## 5. Chạy kiểm thử

```bash
./gradlew testDebugUnitTest            # PeriodUtilsTest, StatsMathTest (32 test, không cần emulator)
./gradlew connectedDebugAndroidTest    # StatsDaoTest (cần emulator)
```

32 unit test đã chạy qua với JDK 21. Các câu SQL trong `StatsDao` cũng đã được chạy thử trên SQLite với dữ liệu mẫu, đặt múi giờ Asia/Ho_Chi_Minh, và cho đúng kết quả tính tay. Phần giao diện chưa được build bằng Android Studio vì còn phụ thuộc vào file của TV1, TV2, TV4, nên sau khi ghép cần build lại một lần.

## 6. Kịch bản demo gợi ý (khoảng 2 phút)

1. Bản debug: nhấn giữ chữ "Tổng quan", chọn OK để sinh 2000 giao dịch. Snackbar hiện thời gian truy vấn (tiêu chí T3.10: dưới khoảng 1 giây).
2. Tổng quan: chuyển tháng trước/sau, rồi bấm "Về tháng này".
3. Thống kê: đổi Tháng → Năm, biểu đồ cột tự chuyển sang 12 tháng. Chạm một cột để xem số tiền chính xác.
4. Bấm lát "Ăn uống" trên biểu đồ tròn: màn Tìm kiếm mở ra, đã lọc sẵn danh mục và kỳ.
5. Gõ "50%" để cho thấy ký tự đặc biệt được tìm đúng. Mở Bộ lọc, đặt khoảng tiền, Áp dụng.
6. Xuất CSV, chọn Chia sẻ, mở file trong Excel: tiếng Việt hiển thị đúng.
