# NUTELYT — Danh sách API Admin

Tài liệu dựa trên [NUTELYT Health Domain and Onboarding Guide](../nutelyt-health-domain-guide.md), đối chiếu controller và cấu hình phân quyền hiện tại.

## 1. Phạm vi và xác thực

Hiện có **23 endpoint yêu cầu quyền ADMIN**: 20 endpoint quản lý 4 health catalog và 3 endpoint dashboard người dùng/doanh thu. Catalog dùng `/api/<catalog>`; dashboard dùng `/api/admin/...`.

- **ADMIN**: gửi JWT có quyền `ROLE_ADMIN` qua `Authorization: Bearer <ADMIN_ACCESS_TOKEN>`.
- **JWT**: yêu cầu đăng nhập, không giới hạn riêng ADMIN.
- **Public**: không cần JWT.
- Base URL minh họa: `http://localhost:8080`.
- `{id}` là UUID của catalog item.

### Đăng nhập admin

| Method | Endpoint | Quyền | Chức năng | HTTP thành công |
|---|---|---|---|---|
| POST | `/api/auth/login` | Public | Đăng nhập bằng tài khoản admin đã có | 200 |

```json
{
  "email": "admin@example.com",
  "password": "<ADMIN_PASSWORD>"
}
```

Gửi body dạng `application/json`. Lấy token từ `result.accessToken` để gọi API quản trị.

Tài khoản ADMIN đầu tiên được `AdminDataSeeder` tạo khi ứng dụng khởi động nếu chưa có bất kỳ tài khoản ADMIN nào, theo `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_FULL_NAME`. Admin không cần HealthProfile. `/api/auth/register` tạo CLIENT, không dùng để tạo ADMIN.

## 2. Diet — Chế độ ăn

| Method | Endpoint | Quyền | Chức năng | HTTP thành công |
|---|---|---|---|---|
| POST | `/api/diets` | ADMIN | Tạo chế độ ăn | 201 |
| GET | `/api/diets` | JWT | Danh sách phân trang, gồm cả mục inactive | 200 |
| GET | `/api/diets/{id}` | JWT | Xem chi tiết | 200 |
| GET | `/api/diets/active` | Public | Danh sách đang hoạt động | 200 |
| PUT | `/api/diets/{id}` | ADMIN | Cập nhật chế độ ăn | 200 |
| PATCH | `/api/diets/{id}/status` | ADMIN | Bật/tắt trạng thái hoạt động | 200 |
| DELETE | `/api/diets/{id}` | ADMIN | Xóa chế độ ăn chưa được sử dụng | 200 |
| POST | `/api/diets/import` | ADMIN | Import Excel | 200 |

## 3. HealthGoal — Mục tiêu sức khỏe

| Method | Endpoint | Quyền | Chức năng | HTTP thành công |
|---|---|---|---|---|
| POST | `/api/health-goals` | ADMIN | Tạo mục tiêu sức khỏe | 201 |
| GET | `/api/health-goals` | JWT | Danh sách phân trang, gồm cả mục inactive | 200 |
| GET | `/api/health-goals/{id}` | JWT | Xem chi tiết | 200 |
| GET | `/api/health-goals/active` | Public | Danh sách đang hoạt động | 200 |
| PUT | `/api/health-goals/{id}` | ADMIN | Cập nhật mục tiêu sức khỏe | 200 |
| PATCH | `/api/health-goals/{id}/status` | ADMIN | Bật/tắt trạng thái hoạt động | 200 |
| DELETE | `/api/health-goals/{id}` | ADMIN | Xóa mục tiêu chưa được sử dụng | 200 |
| POST | `/api/health-goals/import` | ADMIN | Import Excel | 200 |

## 4. MedicalCondition — Bệnh lý

| Method | Endpoint | Quyền | Chức năng | HTTP thành công |
|---|---|---|---|---|
| POST | `/api/medical-conditions` | ADMIN | Tạo bệnh lý | 201 |
| GET | `/api/medical-conditions` | JWT | Danh sách phân trang, gồm cả mục inactive | 200 |
| GET | `/api/medical-conditions/{id}` | JWT | Xem chi tiết | 200 |
| GET | `/api/medical-conditions/active` | Public | Danh sách đang hoạt động | 200 |
| PUT | `/api/medical-conditions/{id}` | ADMIN | Cập nhật bệnh lý | 200 |
| PATCH | `/api/medical-conditions/{id}/status` | ADMIN | Bật/tắt trạng thái hoạt động | 200 |
| DELETE | `/api/medical-conditions/{id}` | ADMIN | Xóa bệnh lý chưa được sử dụng | 200 |
| POST | `/api/medical-conditions/import` | ADMIN | Import Excel | 200 |

## 5. Allergy — Dị ứng

| Method | Endpoint | Quyền | Chức năng | HTTP thành công |
|---|---|---|---|---|
| POST | `/api/allergies` | ADMIN | Tạo dị ứng trong catalog | 201 |
| GET | `/api/allergies` | JWT | Danh sách phân trang, gồm cả mục inactive | 200 |
| GET | `/api/allergies/{id}` | JWT | Xem chi tiết | 200 |
| GET | `/api/allergies/active` | Public | Danh sách đang hoạt động | 200 |
| PUT | `/api/allergies/{id}` | ADMIN | Cập nhật dị ứng | 200 |
| PATCH | `/api/allergies/{id}/status` | ADMIN | Bật/tắt trạng thái hoạt động | 200 |
| DELETE | `/api/allergies/{id}` | ADMIN | Xóa dị ứng chưa được sử dụng | 200 |
| POST | `/api/allergies/import` | ADMIN | Import Excel | 200 |

`customAllergies` do người dùng tự nhập được lưu riêng theo HealthProfile, không tự động trở thành mục trong catalog Allergy.

## 6. Request dùng chung cho 4 catalog

### 6.1. Tạo và cập nhật

Áp dụng cho `POST /api/<catalog>` và `PUT /api/<catalog>/{id}`, với `Content-Type: application/json`.

| Field | Kiểu | Yêu cầu |
|---|---|---|
| `code` | string | Bắt buộc, không trắng, tối đa 50 ký tự; không trùng trong cùng catalog |
| `name` | string | Bắt buộc, không trắng, tối đa 100 ký tự |
| `description` | string | Tùy chọn, tối đa 500 ký tự |
| `iconName` | string | Tùy chọn, tối đa 100 ký tự |
| `iconFamily` | string | Tùy chọn, tối đa 50 ký tự |
| `displayOrder` | integer | Tùy chọn, không âm |
| `color` | string | Tùy chọn, dạng `#RRGGBB`, ví dụ `#22C55E` |
| `isActive` | boolean | Mặc định `true` khi bỏ qua; nên gửi rõ khi cập nhật |

Ví dụ tạo chế độ ăn:

```json
{
  "code": "VEGETARIAN",
  "name": "Ăn chay",
  "description": "Chế độ ăn chay",
  "iconName": "leaf",
  "iconFamily": "Ionicons",
  "displayOrder": 1,
  "color": "#22C55E",
  "isActive": true
}
```

### 6.2. Đổi trạng thái

`PATCH /api/<catalog>/{id}/status` nhận body JSON với `isActive` bắt buộc, không được null:

```json
{
  "isActive": false
}
```

Mục inactive không xuất hiện trong `/active` và không được chọn mới khi đăng ký/cập nhật hồ sơ. Đổi trạng thái không xóa mục khỏi các hồ sơ đã liên kết.

### 6.3. Phân trang và sắp xếp

Áp dụng cho `GET /api/<catalog>`.

| Query parameter | Mặc định | Ý nghĩa |
|---|---|---|
| `page` | `0` | Chỉ số trang, bắt đầu từ 0, không âm |
| `size` | `10` | Số phần tử mỗi trang, phải lớn hơn 0 |
| `sortBy` | Hiệu lực là `displayOrder` | Chấp nhận `code`, `name`, `displayOrder`, `color`, `isActive`; giá trị `createdAt` mặc định của DTO được service chuyển thành `displayOrder` |
| `direction` | `DESC` | `ASC` hoặc `DESC` |

Ví dụ: `GET /api/diets?page=0&size=10&sortBy=displayOrder&direction=ASC`.

DTO có field `search` nhưng service catalog hiện chưa sử dụng để lọc. API `/active` không phân trang và sắp xếp theo `displayOrder` tăng dần, sau đó `name` tăng dần.

### 6.4. Import Excel

`POST /api/<catalog>/import` dùng `multipart/form-data`:

| Tham số | Vị trí | Yêu cầu |
|---|---|---|
| `file` | Multipart part | Bắt buộc, file `.xlsx` hoặc `.xls` |
| `sheetNumber` | Query hoặc form field | Mặc định `1`; số nguyên từ 1 đến tổng số sheet |

Dòng đầu tiên của sheet được chọn phải có đủ header sau; thứ tự cột có thể thay đổi:

```text
code | name | description | iconName | iconFamily | displayOrder | color | isActive
```

- Chỉ import và kiểm tra sheet được chọn.
- Bỏ qua dòng trống; sheet không có dữ liệu hợp lệ bị từ chối.
- Code trùng trong sheet hoặc đã tồn tại trong catalog bị từ chối; import không cập nhật đè dữ liệu cũ.
- Lỗi dữ liệu hủy toàn bộ lần import.
- Ô `isActive` trống mặc định `true`; chấp nhận `true/false`, `1/0`, `yes/no`.
- Kết quả trong `result` gồm `totalRows` và `importedCount`, tính trên các dòng dữ liệu được đọc ở sheet đã chọn.

Ví dụ cURL (Bash):

```bash
curl -X POST "http://localhost:8080/api/allergies/import?sheetNumber=2" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -F "file=@health-catalog.xlsx"
```

## 7. Response và lỗi thường gặp

Response dùng cấu trúc `APIResponse`: `code` là HTTP status dạng số, `success` là boolean, `message` là thông báo, dữ liệu nằm trong `result`. Field null có thể được lược bỏ.

| Thao tác | Nội dung `result` |
|---|---|
| Tạo, đọc chi tiết, cập nhật, đổi trạng thái | Catalog item: `id`, `code`, `name`, `description`, `iconName`, `iconFamily`, `displayOrder`, `color`, `isActive` |
| Đọc danh sách | `data` là danh sách item; `metadata` gồm `page`, `size`, `currentElements`, `totalElements`, `totalPages`, `hasNext`, `hasPrevious` |
| Đọc `/active` | Danh sách catalog item đang hoạt động |
| Import | `totalRows`, `importedCount` |
| Xóa | Không có dữ liệu `result`; HTTP 200 |

| HTTP | Tình huống |
|---|---|
| 400 | Body, UUID, phân trang, trường sắp xếp hoặc dữ liệu import không hợp lệ |
| 401 | Thiếu JWT, JWT không hợp lệ hoặc hết hạn trên endpoint cần xác thực |
| 403 | JWT không có quyền ADMIN khi gọi thao tác quản trị |
| 404 | Không tìm thấy catalog item |
| 409 | Trùng code hoặc xóa item đang được HealthProfile sử dụng |

Khi item đang được sử dụng, có thể chuyển `isActive` thành `false` để ngừng cung cấp lựa chọn mới thay vì xóa.

## 8. Dashboard Admin — Người dùng và doanh thu

Tất cả API dưới đây yêu cầu `Authorization: Bearer <ADMIN_ACCESS_TOKEN>`, quyền `ROLE_ADMIN` và tài khoản đang `ACTIVE`. Thành công trả HTTP 200, dữ liệu ở `result`.

| Method | Endpoint | Chức năng |
|---|---|---|
| GET | `/api/admin/users` | Danh sách tài khoản, tìm kiếm, lọc và phân trang |
| PATCH | `/api/admin/users/{id}/status` | Đổi trạng thái tài khoản CLIENT |
| GET | `/api/admin/revenue` | Tổng doanh thu và số đơn đã thanh toán theo ngày, tháng hoặc năm |

### 8.1. Danh sách người dùng

`GET /api/admin/users`

| Query | Mặc định | Giá trị / ý nghĩa |
|---|---|---|
| `page` | `0` | Số nguyên không âm; trang bắt đầu từ 0 |
| `size` | `10` | Từ 1 đến 100 |
| `sortBy` | `createdAt` | `createdAt`, `updatedAt`, `email`, `fullName`, `code`, `status`, `role` |
| `direction` | `DESC` | `ASC` hoặc `DESC` |
| `search` | Không lọc | Tối đa 100 ký tự; tìm chứa trên email, họ tên, mã user hoặc số điện thoại; bỏ khoảng trắng hai đầu, không phân biệt hoa/thường; rỗng nghĩa là không lọc |
| `status` | Tất cả | `ACTIVE`, `INACTIVE`, `BANNED` |
| `role` | Tất cả | `CLIENT`, `ADMIN` |

Các bộ lọc kết hợp theo AND. Ký tự `%` và `_` trong search được tìm như ký tự thường. Khi giá trị sắp xếp trùng nhau, backend sắp xếp thêm theo UUID để phân trang ổn định. Trang vượt tổng số trang trả danh sách rỗng.

Ví dụ HTTP:

```http
GET /api/admin/users?page=0&size=20&role=CLIENT&status=ACTIVE&search=alice&sortBy=createdAt&direction=DESC
Authorization: Bearer <ADMIN_ACCESS_TOKEN>
```

Response minh họa:

```json
{
  "code": 200,
  "success": true,
  "message": "get users successfully",
  "result": {
    "data": [
      {
        "id": "77aa5891-93e1-4e21-b6f1-1f841abaf210",
        "code": "CLI-EXAMPLE001",
        "email": "alice@example.com",
        "fullName": "Alice",
        "role": "CLIENT",
        "status": "ACTIVE",
        "createdAt": "2026-09-20T10:00:00",
        "updatedAt": "2026-09-20T10:00:00"
      }
    ],
    "metadata": {
      "page": 0,
      "size": 20,
      "currentElements": 1,
      "totalElements": 1,
      "totalPages": 1,
      "hasNext": false,
      "hasPrevious": false
    }
  }
}
```

Mỗi user có các field `id`, `code`, `email`, `phone`, `fullName`, `avatarUrl`, `role`, `status`, `createdAt`, `updatedAt`; field null có thể bị lược bỏ. Hai timestamp của user là `LocalDateTime` theo dữ liệu hiện có, không mang offset. API không trả password/hash, access token hoặc hồ sơ sức khỏe.

### 8.2. Chỉnh sửa trạng thái user

`PATCH /api/admin/users/{id}/status`; `{id}` là UUID, body JSON bắt buộc:

```http
PATCH /api/admin/users/77aa5891-93e1-4e21-b6f1-1f841abaf210/status
Authorization: Bearer <ADMIN_ACCESS_TOKEN>
Content-Type: application/json

{"status":"BANNED"}
```

| Trạng thái | Ý nghĩa |
|---|---|
| `ACTIVE` | Cho phép đăng nhập và sử dụng API cần JWT |
| `INACTIVE` | Ngừng hoạt động tài khoản |
| `BANNED` | Khóa tài khoản |

- Cho phép chuyển giữa cả ba trạng thái trên đối với CLIENT, bao gồm mở khóa bằng `ACTIVE`.
- Chỉ thay đổi trạng thái, không đổi role, không xóa user, hồ sơ, đơn thanh toán hoặc subscription.
- Không cho đổi trạng thái bất kỳ tài khoản ADMIN nào, kể cả chính mình; trả 409.
- Gửi lại cùng trạng thái vẫn thành công, không cập nhật lại dữ liệu.
- Thiếu/null/sai `status` trả 400; không tìm thấy user trả 404.
- Backend kiểm tra trạng thái tài khoản trong quá trình xác thực JWT. Sau khi cập nhật được commit, request tiếp theo dùng JWT cũ của tài khoản `INACTIVE`/`BANNED` bị trả 401; request đang xử lý không bị hủy.
- Khi mở lại `ACTIVE`, JWT cũ còn hạn có thể sử dụng lại; chưa có cơ chế thu hồi token vĩnh viễn theo từng lần khóa.
- Luồng login hiện tại từ chối tài khoản bị khóa/ngừng hoạt động với HTTP 409.

Response dùng `APIResponse<AdminUserResponse>`: `code: 200`, `success: true`, `message: "update user status successfully"`; `result` là object user cùng cấu trúc mỗi phần tử danh sách, chứa trạng thái sau cập nhật.

### 8.3. Doanh thu ngày, tháng, năm

`GET /api/admin/revenue`

| Query | Mặc định | Giá trị / ý nghĩa |
|---|---|---|
| `period` | `DAY` | `DAY`, `MONTH`, `YEAR`, đúng chữ hoa |
| `date` | Ngày hiện tại ở Việt Nam | `YYYY-MM-DD`, ngày hợp lệ, năm từ 2000 đến 9998; chọn ngày/tháng/năm chứa ngày này |

Ví dụ:

```http
GET /api/admin/revenue?period=DAY&date=2026-09-20
Authorization: Bearer <ADMIN_ACCESS_TOKEN>
```

```http
GET /api/admin/revenue?period=MONTH&date=2026-09-20
Authorization: Bearer <ADMIN_ACCESS_TOKEN>
```

```http
GET /api/admin/revenue?period=YEAR&date=2026-09-20
Authorization: Bearer <ADMIN_ACCESS_TOKEN>
```

Quy tắc tính:

- Doanh thu = tổng `MembershipOrder.amount` của các đơn `PAID`, currency `VND`, theo `paidAt`; không dùng ngày tạo đơn hay thời gian gửi từ ngân hàng.
- Lấy giá đã lưu trên đơn, không lấy giá gói hiện tại. Mỗi đơn được tính một lần; webhook gửi lại không làm tăng doanh thu.
- Không cộng đơn PENDING, EXPIRED, CANCELLED, đơn không có `paidAt`, giao dịch sai tiền/bị từ chối hoặc tiền không gắn với đơn PAID.
- Theo múi giờ `Asia/Ho_Chi_Minh`: DAY từ 00:00 ngày chọn đến trước 00:00 ngày kế; MONTH từ đầu tháng đến trước đầu tháng kế; YEAR từ đầu năm đến trước đầu năm kế.
- `fromDate` và `toDate` trong response là ngày đầu/cuối kỳ, đều tính trong kỳ. Ví dụ tháng 2 năm nhuận kết thúc ngày 29.
- Không có đơn hợp lệ trả `totalRevenue: 0`, `paidOrders: 0`. Kỳ hiện tại phản ánh dữ liệu đã được ghi nhận tại lúc truy vấn.
- Đây là doanh thu membership đã xác nhận, chưa trừ phí/hoàn tiền và không phải báo cáo lợi nhuận. API trả tổng của một kỳ, chưa trả chuỗi điểm biểu đồ.

Response minh họa cho tháng 9/2026, có một đơn 59.000 và một đơn 590.000 VND:

```json
{
  "code": 200,
  "success": true,
  "message": "get revenue successfully",
  "result": {
    "period": "MONTH",
    "date": "2026-09-20",
    "fromDate": "2026-09-01",
    "toDate": "2026-09-30",
    "timezone": "Asia/Ho_Chi_Minh",
    "currency": "VND",
    "totalRevenue": 649000,
    "paidOrders": 2,
    "generatedAt": "2026-09-20T03:00:00Z"
  }
}
```

`totalRevenue` là số nguyên VND; `paidOrders` là số đơn được cộng vào doanh thu; `generatedAt` là timestamp UTC khi backend tạo kết quả.

### 8.4. Lỗi và luồng tích hợp FE

| HTTP | Tình huống |
|---|---|
| 400 | UUID, enum, ngày, page/size, sortBy, search hoặc body không hợp lệ |
| 401 | Thiếu/sai/hết hạn JWT hoặc tài khoản trong JWT không tồn tại/không ACTIVE |
| 403 | Tài khoản đã xác thực nhưng không có quyền ADMIN |
| 404 | User cần đổi trạng thái không tồn tại |
| 409 | Cố thay đổi trạng thái tài khoản ADMIN |

Lỗi dùng `APIResponse`, ví dụ `{"code":409,"success":false,"message":"Only CLIENT account status can be changed"}`. `code` là HTTP status dạng số; lỗi validation có thể kèm danh sách chi tiết ở `result`.

1. Đăng nhập bằng tài khoản ADMIN qua `POST /api/auth/login`, lấy `result.accessToken`.
2. Tải bảng user bằng `GET /api/admin/users`; dùng `result.data` và `result.metadata`. Khi đổi bộ lọc, đưa `page` về 0.
3. Tải các thẻ doanh thu hôm nay/tháng này/năm nay bằng ba lần GET với `period=DAY`, `MONTH`, `YEAR`; bỏ `date` để backend lấy ngày Việt Nam hiện tại.
4. Khi người quản trị chọn kỳ khác, gửi `date` tương ứng và định dạng `totalRevenue` theo VND.
5. Khi đổi trạng thái CLIENT, gửi PATCH rồi cập nhật hàng từ `result` hoặc tải lại danh sách; tải lại nếu bộ lọc trạng thái làm hàng không còn phù hợp.
6. Gặp 401 thì quay về luồng đăng nhập; gặp 403 thì hiển thị không có quyền. Các API dashboard không yêu cầu polling.

Không cần biến môi trường mới. Dùng database/JWT và tài khoản ADMIN đã cấu hình; doanh thu chỉ có dữ liệu sau khi luồng thanh toán ghi nhận đơn PAID. Kiểm thử query/biên thời gian có H2 trong test; cần kiểm tra dữ liệu doanh thu thực tế trên môi trường MySQL triển khai.

## 9. Các chức năng chưa có API quản trị riêng

Chưa có endpoint đổi role hoặc đổi trạng thái tài khoản ADMIN, sửa HealthProfile của người khác, xem toàn bộ đơn membership, xác nhận PAID thủ công, đối soát hoặc hoàn tiền.

Các API `/api/health-profiles/me...` và `/api/membership/...` xử lý dữ liệu của người dùng trong JWT, không cung cấp quyền quản trị dữ liệu của người khác. `/api/payments/sepay/webhook` dành cho SePay và xác thực HMAC, không dùng JWT admin.

## 10. Nguồn đối chiếu

- [Health Domain and Onboarding Guide](../nutelyt-health-domain-guide.md)
- [Các controller](../src/main/java/com/nqt/nutelyt_be/controller)
- [SecurityConfig](../src/main/java/com/nqt/nutelyt_be/config/SecurityConfig.java)
- [CatalogItemRequest](../src/main/java/com/nqt/nutelyt_be/model/request/CatalogItemRequest.java)
- [AbstractCatalogService](../src/main/java/com/nqt/nutelyt_be/service/implement/AbstractCatalogService.java)
