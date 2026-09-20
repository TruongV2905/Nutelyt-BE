# NUTELYT Health Domain and Onboarding Guide

## 1. Mục tiêu

Tài liệu này tập trung các quy tắc nghiệp vụ và hướng dẫn sử dụng API của NUTELYT: health catalog, đăng ký tài khoản, HealthProfile và membership/thanh toán SePay. Các module mới phải bổ sung nghiệp vụ, API và ví dụ sử dụng trực tiếp tại đây.

Quy tắc kiến trúc, package, security, validation, response và generator nằm trong `nutelyt-source-structure-guide.md`. Không đưa business rule cụ thể trở lại source-structure guide.

---

## 2. Health catalog

Các domain sau là health catalog dùng chung:

- `Diet`
- `HealthGoal`
- `MedicalCondition`
- `Allergy`

Chúng có cùng schema:

```text
id
code
name
description
iconName
iconFamily
displayOrder
color
isActive
```

Các field và xử lý chung nằm trong:

```text
CatalogItem
CatalogItemRequest
CatalogItemResponse
CatalogItemRepository
AbstractCatalogService
```

Mỗi domain vẫn giữ class riêng cho Entity, Request, Response, Repository, Mapper, Service Interface, Service Implementation và Controller. Không sao chép lại toàn bộ CRUD/import khi có thể kế thừa contract catalog chung.

---

## 3. Quan hệ với HealthProfile

### HealthGoal

Mỗi HealthProfile bắt buộc chọn đúng một HealthGoal. Một HealthGoal catalog phải dùng lại được cho nhiều profile:

```text
HealthGoal 1 ───────< HealthProfile
```

JPA mapping:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "health_goal_id", nullable = false)
```

Không dùng `@OneToOne`: mapping đó sẽ khiến một HealthGoal chỉ gán được cho một user, trong khi đây là catalog dùng chung.

### Diet

Diet là lựa chọn tùy chọn. Một profile có thể không chọn Diet hoặc chọn một Diet; một Diet dùng lại được cho nhiều profile:

```text
Diet 1 ───────< HealthProfile
```

JPA mapping không được bắt buộc foreign key:

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "diet_id")
```

### MedicalCondition

MedicalCondition là lựa chọn tùy chọn và có quan hệ nhiều-nhiều:

```text
HealthProfile >──────< MedicalCondition
```

Mapping chuẩn:

```java
@ManyToMany
@JoinTable(name = "health_profile_medical_conditions")
```

Danh sách MedicalCondition được phép rỗng. Không cascade persist/remove từ HealthProfile sang catalog. Xóa catalog item đang được profile sử dụng phải trả `CONFLICT` thay vì để lỗi foreign key đi ra API.

---

## 4. Quy tắc đăng ký

Thông tin sức khỏe bắt buộc:

```text
heightCm
weightKg
activityLevel
healthGoalId
```

Thông tin tùy chọn:

```text
dietId
medicalConditionIds
allergyIds
customAllergies
```

Quy tắc:

- `heightCm` và `weightKg` phải dương.
- `activityLevel` phải qua `EnumValidator`.
- `healthGoalId` bắt buộc tồn tại và có `isActive = true`.
- Nếu có `dietId`, Diet phải tồn tại và active.
- Nếu có `medicalConditionIds`, mọi ID phải tồn tại và active.
- Bỏ qua `dietId` phải lưu `diet = null`.
- Bỏ qua hoặc gửi danh sách rỗng `medicalConditionIds` phải lưu collection rỗng.
- Dị ứng hoàn toàn tùy chọn: bỏ qua, gửi `null` hoặc `[]` cho `allergyIds`/`customAllergies` đều hợp lệ và lưu collection rỗng. Nếu chọn ID thì ID phải tồn tại và active; tên tự nhập vẫn phải hợp lệ.
- User và HealthProfile phải được lưu trong cùng transaction.
- Với lựa chọn catalog, client chỉ gửi UUID; service phải resolve catalog từ repository, không tin name/code do client gửi. Riêng `customAllergies` nhận tên tự nhập và lưu riêng theo profile.

Frontend lấy lựa chọn qua các endpoint public:

```text
GET /api/diets/active
GET /api/health-goals/active
GET /api/medical-conditions/active
GET /api/allergies/active
```

Chỉ các endpoint `/active` được public. CRUD đầy đủ, import và đổi trạng thái catalog vẫn yêu cầu JWT; thao tác ghi yêu cầu `ROLE_ADMIN`.

---

## 5. Contract CRUD và import catalog

Mỗi health catalog có:

```text
POST   /api/<catalog>
GET    /api/<catalog>/{id}
GET    /api/<catalog>
GET    /api/<catalog>/active
PUT    /api/<catalog>/{id}
PATCH  /api/<catalog>/{id}/status
DELETE /api/<catalog>/{id}
POST   /api/<catalog>/import
```

Excel dùng các header sau; thứ tự cột có thể thay đổi:

```text
code
name
description
iconName
iconFamily
displayOrder
color
isActive
```

`AbstractCatalogService` giữ CRUD, phân trang, validation import, kiểm tra duplicate code và parse field chung. Service domain chỉ cung cấp mapper, tên catalog, repository và kiểm tra item có đang được profile sử dụng hay không.

### Chọn sheet khi import Excel

Áp dụng cho cả `/api/diets/import`, `/api/health-goals/import`, `/api/medical-conditions/import` và `/api/allergies/import`.

- Gửi `POST` dạng `multipart/form-data`, part `file` là file `.xlsx` hoặc `.xls`.
- Tham số `sheetNumber` là số thứ tự sheet **bắt đầu từ 1** (thứ tự tab trong workbook, không phải tên sheet); truyền bằng query parameter hoặc form field.
- Không gửi `sheetNumber` thì mặc định `1`, tương thích request cũ. Ví dụ `sheetNumber=2` chỉ import sheet thứ hai.
- Số sheet phải là số nguyên từ 1 đến tổng số sheet. Giá trị không hợp lệ bị từ chối trước khi ghi dữ liệu, không tự chuyển sang sheet khác.
- Dòng đầu tiên của sheet được chọn phải chứa các header quy định ở trên. Chỉ sheet được chọn được kiểm tra header, dữ liệu và code trùng; lỗi dữ liệu sẽ hủy toàn bộ lần import.
- Sheet không có dòng dữ liệu hợp lệ bị từ chối. Response giữ nguyên `totalRows` và `importedCount`, tính trên sheet được chọn.

Ví dụ chọn sheet thứ hai (Bearer token của ADMIN):

```bash
curl -X POST "http://localhost:8080/api/allergies/import?sheetNumber=2" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -F "file=@health-catalog.xlsx"
```

Trong Swagger, chọn file rồi nhập `sheetNumber` tại endpoint import tương ứng.

---

## 6. API cập nhật health status

Các endpoint self-service lấy user từ subject UUID của JWT, không nhận `userId` tùy ý:

```text
GET    /api/health-profiles/me
PUT    /api/health-profiles/me/status
PUT    /api/health-profiles/me/diet/{dietId}
DELETE /api/health-profiles/me/diet
PUT    /api/health-profiles/me/health-goal/{healthGoalId}
POST   /api/health-profiles/me/medical-conditions/{medicalConditionId}
DELETE /api/health-profiles/me/medical-conditions/{medicalConditionId}
```

Quy tắc:

- HealthGoal không được xóa khỏi profile, chỉ được đổi sang một mục active khác.
- Diet có thể gán, đổi hoặc xóa khỏi profile.
- MedicalCondition có thể thêm hoặc xóa; collection được phép rỗng.
- Chỉ được gán catalog item đang active.
- Sau khi đổi chiều cao/cân nặng, service phải flush trước khi map response để BMI/BMR là giá trị mới.

## 7. Allergy — dị ứng có sẵn và tự nhập

- `Allergy` kế thừa catalog chung, có đầy đủ CRUD, trạng thái và import Excel tại `/api/allergies`. Thao tác ghi yêu cầu `ROLE_ADMIN`; `/active` public để lấy các lựa chọn khi đăng ký.
- `HealthProfile.allergies` là quan hệ many-to-many qua `health_profile_allergies`, không cascade sang catalog. Không được xóa mục đang được profile sử dụng (trả `CONFLICT`).
- `HealthProfile.customAllergies` là collection tên lưu riêng theo profile trong `health_profile_custom_allergies`. Tên tự nhập không tự động trở thành catalog dùng chung.
- `RegisterRequest` và `HealthProfileRequest` nhận thêm `allergyIds` (UUID của mục active) và `customAllergies` (tên tự nhập). Cả hai tùy chọn; null, bỏ qua hoặc danh sách rỗng nghĩa là không chọn/xóa lựa chọn tương ứng khi thay thế.
- Mỗi tên tự nhập không được trắng, tối đa 100 ký tự; tối đa 50 tên. Service bỏ khoảng trắng ở hai đầu và gộp tên trùng không phân biệt hoa/thường.
- `PUT /api/health-profiles/me/allergies` thay thế riêng toàn bộ lựa chọn dị ứng, lấy chủ hồ sơ từ JWT. Gửi hai danh sách rỗng để xóa hết dị ứng. Không ảnh hưởng các thông tin sức khỏe khác.
- Response hồ sơ có `allergies` (catalog DTO) và `customAllergies` (danh sách tên).

Người dùng không có dị ứng có thể bỏ qua cả hai field khi đăng ký. Với API thay thế `PUT /api/health-profiles/me/allergies`, các body `{}`, `{"allergyIds": null, "customAllergies": null}` hoặc `{"allergyIds": [], "customAllergies": []}` đều xóa hết lựa chọn dị ứng hiện tại. Không cần tạo mục catalog mang tên “Không dị ứng”.

Ví dụ body cho `PUT /api/health-profiles/me/allergies` (thay UUID bằng ID lấy từ `/api/allergies/active`):

```json
{
  "allergyIds": ["2a78919d-027d-45bd-a7b0-4569eb5d0534"],
  "customAllergies": ["Phấn hoa", "Lông mèo"]
}
```

Admin tạo hoặc import dữ liệu catalog trước khi frontend có lựa chọn có sẵn. Schema mới được tạo theo cấu hình Hibernate `ddl-auto: update` hiện tại.

## 8. Khởi tạo tài khoản ADMIN

`AdminDataSeeder` chạy khi khởi động ứng dụng. Nếu database có bất kỳ tài khoản role `ADMIN` nào (kể cả `INACTIVE`/`BANNED`), seeder không tạo thêm và không thay đổi thông tin tài khoản.

Nếu chưa có ADMIN, cấu hình trong `.env` hoặc biến môi trường:

```properties
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=<mat-khau-rieng-cua-ban>
ADMIN_FULL_NAME=Administrator
```

- Email và mật khẩu bắt buộc khi chưa có ADMIN; tên mặc định `Administrator`.
- Mật khẩu dài 8–72 ký tự, tối đa 72 byte UTF-8, được mã hóa qua `PasswordEncoder` (BCrypt). Không ghi mật khẩu ra log.
- Tài khoản mới có role `ADMIN`, status `ACTIVE`, gender `UNKNOWN`; mã `ADM-...` được entity tự sinh. Admin không cần HealthProfile.
- Nếu thiếu/sai cấu hình hoặc email đã thuộc tài khoản khác, ứng dụng báo lỗi khởi động; không tự nâng role tài khoản đó.
- Sau khi có ADMIN, thay đổi biến môi trường không đổi email/mật khẩu tài khoản đã lưu.

---

## 9. Membership và thanh toán SePay

### 9.1. Gói và quy tắc nghiệp vụ

Người dùng mua Premium bằng chuyển khoản QR. Backend xác định giá, nhận webhook đã xác thực từ SePay rồi cấp quyền membership. Dữ liệu sức khỏe/onboarding không thay đổi khi mua gói.

| `planCode` | Giá VND | Thời hạn | `dailyAiLimit` |
|---|---:|---|---:|
| `BASIC` | 0 | Gói mặc định khi không có Premium còn hiệu lực | 5 |
| `PREMIUM_MONTHLY` | 59000 | 1 tháng lịch | 50 |
| `PREMIUM_YEARLY` | 590000 | 12 tháng lịch | 100 |

- BASIC không tạo đơn thanh toán hoặc subscription. API tạo đơn chỉ chấp nhận hai gói Premium.
- Giá lấy từ backend; frontend chỉ gửi `planCode`, trường `amount` gửi thêm bị bỏ qua.
- User phải có trạng thái ACTIVE. Khi đã có Premium còn hiệu lực, tạo đơn mới bị từ chối với HTTP 409.
- Mỗi lần POST thành công tạo một đơn mới; hiện chưa tái sử dụng đơn PENDING hoặc hỗ trợ idempotency key cho API tạo đơn. Frontend tránh gửi POST nhiều lần khi người dùng bấm liên tiếp; giữ `orderCode` để mở lại đơn qua GET.
- Đơn có hạn thanh toán mặc định 15 phút. Mã mới có dạng `MEM` + 20 ký tự hex viết hoa, ví dụ `MEM0123456789ABCDEF0123`.
- Chỉ webhook hợp lệ mới xác nhận thanh toán. Frontend không có API tự đánh dấu PAID.
- Thanh toán hợp lệ ghi giao dịch SUCCESS, chuyển đơn PAID và tạo subscription ACTIVE trong cùng transaction. Webhook trùng không cấp gói lần nữa.
- Thời hạn gói tính từ lúc kích hoạt, cộng tháng lịch theo `Asia/Ho_Chi_Minh`. Hết hạn thì quyền hiện tại trở về BASIC.
- `dailyAiLimit` là giới hạn theo gói, không phải số lượt còn lại; chưa có API AI tích hợp tiêu hao quota.

### 9.2. Xác thực và danh sách API

Ví dụ dùng backend `http://localhost:8080`; thay bằng URL môi trường đang chạy. Các token, tài khoản và mã giao dịch trong ví dụ chỉ là placeholder/dữ liệu minh họa.

Tất cả `/api/membership/**` yêu cầu `Authorization: Bearer <ACCESS_TOKEN>`. Chủ đơn lấy từ subject UUID của JWT, không gửi `userId` trong body/query. Các API này không yêu cầu riêng role ADMIN; người dùng chỉ xem dữ liệu của mình. Đơn không tồn tại hoặc thuộc người khác đều trả 404.

| Method | URL | Chức năng | Thành công |
|---|---|---|---|
| POST | `/api/membership/orders` | Tạo đơn và hướng dẫn chuyển khoản | 201 |
| GET | `/api/membership/orders/{orderCode}` | Đọc trạng thái, mở lại QR của đơn còn hạn | 200 |
| GET | `/api/membership/orders/{orderCode}/receipt` | Lấy biên nhận đơn PAID | 200 |
| GET | `/api/membership/me` | Gói và thời hạn membership hiện tại | 200 |
| GET | `/api/membership/history` | Lịch sử đơn của người dùng, có phân trang | 200 |
| POST | `/api/payments/sepay/webhook` | SePay gửi thông báo giao dịch; xác thực HMAC, không dùng JWT người dùng | 200 |

Response dùng `APIResponse`: `code` là số HTTP status, `success` là boolean, `message` là thông báo, dữ liệu ở `result`. Field null được lược bỏ theo cấu hình hiện tại; client cần xử lý field không xuất hiện.

### 9.3. Tạo đơn và lấy QR

`POST /api/membership/orders`, `Content-Type: application/json`.

| Body field | Bắt buộc | Giá trị |
|---|---|---|
| `planCode` | Có | `PREMIUM_MONTHLY` hoặc `PREMIUM_YEARLY`, đúng chữ hoa |

```bash
curl -X POST "http://localhost:8080/api/membership/orders" \
  -H "Authorization: Bearer <ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"planCode":"PREMIUM_MONTHLY"}'
```

Response mẫu HTTP 201:

```json
{
  "code": 201,
  "success": true,
  "message": "Membership order created",
  "result": {
    "orderCode": "MEM0123456789ABCDEF0123",
    "planCode": "PREMIUM_MONTHLY",
    "amount": 59000,
    "currency": "VND",
    "status": "PENDING",
    "createdAt": "2026-09-20T03:00:00Z",
    "expiresAt": "2026-09-20T03:15:00Z",
    "paymentInstruction": {
      "paymentContent": "MEM0123456789ABCDEF0123",
      "bankAccountNumber": "<RECEIVING_ACCOUNT>",
      "bankCode": "<BANK_CODE>",
      "bankAccountName": "<ACCOUNT_NAME>",
      "qrUrl": "https://vietqr.app/img?acc=<RECEIVING_ACCOUNT>&bank=<BANK_CODE>&amount=59000&des=MEM0123456789ABCDEF0123"
    }
  }
}
```

Frontend lưu `result.orderCode`, hiển thị ảnh từ `result.paymentInstruction.qrUrl`, số tiền `result.amount` và thời gian còn lại từ `result.expiresAt`. Nếu người dùng chuyển thủ công, dùng chính xác tài khoản và `paymentContent` trả về. `paidAt` chưa có khi đơn chưa thanh toán. Mốc thời gian có hậu tố `Z` là UTC, frontend chuyển sang múi giờ hiển thị phù hợp.

### 9.4. Đọc trạng thái và polling thanh toán

`GET /api/membership/orders/{orderCode}` không có body; thay path bằng mã nhận khi tạo đơn.

```bash
curl "http://localhost:8080/api/membership/orders/MEM0123456789ABCDEF0123" \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

Response có cùng các field của đơn ở mục 9.3, `code: 200`, `message: "Membership order"`. Ví dụ sau thanh toán:

```json
{
  "code": 200,
  "success": true,
  "message": "Membership order",
  "result": {
    "orderCode": "MEM0123456789ABCDEF0123",
    "planCode": "PREMIUM_MONTHLY",
    "amount": 59000,
    "currency": "VND",
    "status": "PAID",
    "createdAt": "2026-09-20T03:00:00Z",
    "expiresAt": "2026-09-20T03:15:00Z",
    "paidAt": "2026-09-20T03:02:00Z"
  }
}
```

`expiresAt` trong đơn là hạn thanh toán QR, không phải hạn Premium. Hạn Premium lấy ở `/api/membership/me`. Chỉ đơn PENDING còn hạn mới có `paymentInstruction`; API đọc đơn PENDING cũng cần cấu hình SePay để tạo hướng dẫn này.

| `status` của đơn | Ý nghĩa và cách frontend xử lý |
|---|---|
| `PENDING` | Chờ xác nhận; tiếp tục đọc trạng thái khi đơn còn hạn |
| `PAID` | Đã thanh toán; dừng polling, tải lại membership và biên nhận |
| `EXPIRED` | Quá hạn; dừng polling, không dùng QR cũ; nếu đã chuyển tiền thì liên hệ hỗ trợ đối soát |
| `CANCELLED` | Dừng polling; enum có sẵn nhưng chưa có API hủy đơn cho client |
| `REFUNDED` | Dừng polling; enum có sẵn nhưng chưa triển khai luồng hoàn tiền |

Frontend có thể polling mỗi 3–5 giây khi màn hình thanh toán đang mở (đề xuất phía client, không phải cấu hình backend). Khi đồng hồ đếm về 0, đọc trạng thái một lần nữa để cập nhật kết quả; không tự coi đơn đã PAID. Dừng polling khi rời màn hình hoặc gặp trạng thái kết thúc. Lỗi mạng/5xx không có nghĩa là thanh toán thất bại; retry GET với khoảng chờ, không tự tạo thêm đơn.

### 9.5. Xem gói hiện tại

```bash
curl "http://localhost:8080/api/membership/me" \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

Ví dụ Premium đã kích hoạt:

```json
{
  "code": 200,
  "success": true,
  "message": "Current membership",
  "result": {
    "planCode": "PREMIUM_MONTHLY",
    "dailyAiLimit": 50,
    "startedAt": "2026-09-20T03:02:00Z",
    "expiresAt": "2026-10-20T03:02:00Z"
  }
}
```

Không có subscription ACTIVE còn hiệu lực thì `result` là `{"planCode":"BASIC","dailyAiLimit":5}`; không có `startedAt`/`expiresAt`. Backend kiểm tra hạn thực tế, không cần chờ job cập nhật trạng thái hết hạn.

### 9.6. Xem biên nhận

```bash
curl "http://localhost:8080/api/membership/orders/MEM0123456789ABCDEF0123/receipt" \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

Chỉ lấy được khi đơn PAID và có giao dịch SUCCESS tương ứng. Đây là biên nhận thanh toán, chưa phải hóa đơn điện tử/VAT.

```json
{
  "code": 200,
  "success": true,
  "message": "Payment receipt",
  "result": {
    "orderCode": "MEM0123456789ABCDEF0123",
    "planCode": "PREMIUM_MONTHLY",
    "amount": 59000,
    "currency": "VND",
    "gateway": "MBBank",
    "referenceCode": "EXAMPLE_REFERENCE",
    "sepayTransactionId": 123,
    "paidAt": "2026-09-20T03:02:00Z"
  }
}
```

### 9.7. Xem lịch sử và phân trang

```bash
curl "http://localhost:8080/api/membership/history?page=0&size=10&sortBy=createdAt&direction=DESC" \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

| Query | Mặc định | Giá trị hợp lệ |
|---|---|---|
| `page` | `0` | Số nguyên >= 0, đếm trang từ 0 |
| `size` | `10` | Số nguyên 1–100 |
| `sortBy` | `createdAt` | `createdAt`, `amount`, `expiresAt`, `status` |
| `direction` | `DESC` | `ASC` hoặc `DESC` |

DTO chung có field `search` nhưng API membership hiện không áp dụng tìm kiếm; không dùng field này để lọc lịch sử. Lịch sử chứa tất cả đơn của user, bao gồm chưa thanh toán/hết hạn. Mỗi phần tử `result.data` có cấu trúc đơn như mục 9.4 nhưng không kèm `paymentInstruction`.

Ví dụ khi chưa có đơn:

```json
{
  "code": 200,
  "success": true,
  "message": "Membership history",
  "result": {
    "data": [],
    "metadata": {
      "page": 0,
      "size": 10,
      "currentElements": 0,
      "totalElements": 0,
      "totalPages": 0,
      "hasNext": false,
      "hasPrevious": false
    }
  }
}
```

Frontend đọc danh sách từ `result.data`, tổng số dòng/trang từ `result.metadata`, dùng `hasNext`/`hasPrevious` để điều khiển chuyển trang.

### 9.8. Webhook SePay và kết quả đối soát

`POST /api/payments/sepay/webhook` dành cho SePay gọi, không phải API frontend xác nhận đã trả tiền. Request dùng `Content-Type: application/json` và hai header bắt buộc về nghiệp vụ:

```http
POST /api/payments/sepay/webhook
Content-Type: application/json
X-SePay-Signature: sha256=<HMAC_HEX>
X-SePay-Timestamp: <UNIX_SECONDS>
```

Body minh họa, cần ký lại đúng bytes và timestamp khi thử:

```json
{
  "id": 123,
  "gateway": "MBBank",
  "transactionDate": "2026-09-20 10:02:00",
  "accountNumber": "<RECEIVING_ACCOUNT>",
  "subAccount": "",
  "code": "MEM0123456789ABCDEF0123",
  "content": "MEM0123456789ABCDEF0123",
  "transferType": "in",
  "transferAmount": 59000,
  "referenceCode": "EXAMPLE_REFERENCE"
}
```

`id` là số nguyên dương, `transferAmount` là VND nguyên không âm; `gateway`, `transactionDate`, `accountNumber`, `transferType` không được trống. `transactionDate` theo định dạng `yyyy-MM-dd HH:mm:ss`, múi giờ Việt Nam. `subAccount`, `code`, `content`, `referenceCode` có thể không có; nếu `code` trống thì backend tìm đúng một mã đơn nguyên vẹn trong `content`. HMAC-SHA256 ký `{timestamp}.{raw_body}` với secret cấu hình; timestamp mặc định chỉ được lệch tối đa 300 giây. Không đưa secret vào frontend.

Backend kiểm tra đúng tiền vào (`in`), gateway, tài khoản và sub-account đã cấu hình, số tiền đúng đơn, thời gian hợp lệ, đơn PENDING còn hạn và user chưa có Premium còn hiệu lực.

| Tình huống | Trạng thái giao dịch nội bộ | Kết quả |
|---|---|---|
| Tất cả điều kiện hợp lệ | `SUCCESS` | Đơn PAID, cấp Premium |
| Gửi lại cùng SePay `id` đã xử lý | Giữ kết quả đã lưu | Không cấp gói lần nữa |
| Không xác định được đơn | `ORDER_NOT_FOUND` | Ghi nhận để đối soát |
| Thiếu/thừa tiền | `INVALID_AMOUNT` | Không cấp gói; đơn còn PENDING cho tới khi hết hạn |
| Đơn đã PAID, có giao dịch khác gửi đến | `ORDER_ALREADY_PAID` | Không cấp gói lần nữa |
| Sai tài khoản/gateway/sub-account, tiền ra, đơn hết hạn/hủy, user không active hoặc đã có Premium | `REJECTED` | Không cấp gói; cần đối soát nếu đã chuyển tiền |

Không cộng dồn các lần chuyển thiếu tiền. Đơn hết hạn tại thời điểm backend xử lý bị từ chối kể cả tiền đã chuyển trước hạn nhưng webhook đến chậm. Chưa có API đối soát/hoàn tiền tự động cho người dùng.

Webhook đã xử lý về mặt kỹ thuật trả HTTP 200:

```json
{"code":200,"success":true,"message":"Webhook received"}
```

`success: true` ở webhook chỉ xác nhận đã nhận/xử lý thông báo, không có nghĩa đơn chắc chắn PAID; frontend đọc trạng thái đơn. Sai chữ ký/timestamp trả 401, payload sai trả 400, cấu hình chưa sẵn sàng trả 503, lỗi database chưa xử lý được trả lỗi để SePay retry. Raw payload, content, description, accumulated và header chứa chữ ký/secret không được lưu vào ledger; giữ các trường giao dịch cần cho đối soát.

### 9.9. Lỗi thường gặp khi dùng API membership

**Webhook thử bị 401:** xem `message` trong lịch sử gửi webhook của SePay/ngrok. Nếu là `Missing SePay HMAC headers: configure HMAC-SHA256 authentication on the SePay webhook`, request thiếu `X-SePay-Signature` hoặc `X-SePay-Timestamp`. Chọn **HMAC-SHA256** trong cấu hình webhook SePay, đặt secret giống `SEPAY_WEBHOOK_SECRET`, lưu và gửi thử lại. Endpoint hiện không nhận chế độ không xác thực hoặc API Key; không bỏ kiểm tra chữ ký để giao dịch thử đi qua.

Các thông báo 401 khác: `Invalid SePay HMAC header format` (header sai định dạng), `SePay webhook timestamp is outside the allowed time window` (timestamp lệch quá cửa sổ cho phép), `Invalid SePay webhook signature` (chữ ký không khớp secret/body). Không cung cấp secret trong log hỗ trợ. Sau khi đổi `.env`, khởi động lại backend; nếu đơn đã hết hạn thì tạo đơn mới để thử. HTTP 200 từ webhook chỉ xác nhận thông báo được xử lý, kiểm tra PAID qua API đơn để biết kết quả thanh toán.

| HTTP | Tình huống | Cách xử lý |
|---|---|---|
| 400 | Thiếu/sai `planCode`, chọn BASIC để tạo đơn; page/size/sortBy ngoài giới hạn | Kiểm tra body/query theo các bảng trên |
| 401 | Thiếu JWT hoặc token không hợp lệ/hết hạn | Đăng nhập/làm mới token theo luồng authentication |
| 403 | User không ACTIVE | Không tiếp tục thanh toán, kiểm tra trạng thái tài khoản |
| 404 | User/đơn không tồn tại, đơn thuộc người khác; không tìm thấy giao dịch SUCCESS khi lấy receipt | Kiểm tra tài khoản đăng nhập và `orderCode`; liên hệ hỗ trợ nếu dữ liệu đã thanh toán không khớp |
| 409 | Đã có Premium còn hiệu lực hoặc lấy receipt khi đơn chưa PAID | Đọc `/me` hoặc trạng thái đơn để hiển thị phù hợp |
| 503 | SePay tắt/thiếu cấu hình khi tạo đơn, tạo lại hướng dẫn QR hoặc nhận webhook | Kiểm tra cấu hình backend; chưa cho người dùng bắt đầu thanh toán |
| 500 | Lỗi server/database chưa xử lý được | Kiểm tra lại bằng GET; không suy luận đã thanh toán chỉ từ lỗi này |

Ví dụ khi đang có Premium:

```json
{
  "code": 409,
  "success": false,
  "message": "An active Premium subscription already exists"
}
```

`ACTIVE_SUBSCRIPTION_EXISTS` là tên ErrorCode nội bộ; response hiện trả `code: 409`, không trả tên enum trong trường `code`. Lỗi validation có thể có `result` là danh sách thông báo field.

### 9.10. Cấu hình và trình tự tích hợp

Điền `.env` hoặc biến môi trường deployment theo `.env.example`. Không commit secret, token hoặc thông tin ngân hàng thật.

| Biến | Mục đích / mặc định |
|---|---|
| `SEPAY_ENABLED` | `false`; đổi thành `true` khi đã cấu hình đầy đủ |
| `SEPAY_WEBHOOK_SECRET` | Secret HMAC dùng chung với webhook trên SePay |
| `SEPAY_BANK_ACCOUNT_NUMBER` | Tài khoản nhận tiền |
| `SEPAY_BANK_CODE` | Mã ngân hàng dùng tạo QR |
| `SEPAY_BANK_ACCOUNT_NAME` | Tên người/tổ chức nhận tiền |
| `SEPAY_BANK_GATEWAY` | Tên gateway đúng với payload SePay, có thể khác mã dùng tạo QR |
| `SEPAY_BANK_SUB_ACCOUNT` | Mặc định trống; cấu hình nếu dùng tài khoản ảo/sub-account |
| `SEPAY_ORDER_EXPIRATION_MINUTES` | `15`, số nguyên dương |
| `SEPAY_TIMESTAMP_TOLERANCE_SECONDS` | `300`, số nguyên dương |

Trên SePay, liên kết đúng tài khoản ngân hàng rồi tạo webhook POST JSON tới `https://<backend>/api/payments/sepay/webhook`, chọn HMAC-SHA256 và nhập cùng secret. Cấu hình mã thanh toán tương thích `MEM[A-F0-9]{20}` hoặc cho phép webhook không có `code` để backend trích từ `content`. Xem thêm [hướng dẫn triển khai SePay](docs/sepay-payment.md) cho chi tiết vận hành.

Trình tự frontend:

1. Đăng nhập và gọi `GET /api/membership/me` để biết gói hiện tại.
2. User chọn gói Premium; gọi `POST /api/membership/orders` một lần và lưu `orderCode`.
3. Hiển thị QR, số tiền, nội dung chuyển khoản và hạn thanh toán từ response.
4. Poll `GET /api/membership/orders/{orderCode}` trong thời gian chờ; chỉ hiển thị thanh toán thành công khi backend trả PAID.
5. Khi PAID, tải lại `/api/membership/me`, lấy `/receipt` nếu cần và cập nhật màn hình quyền lợi.
6. Dùng `/api/membership/history` để mở lại lịch sử. Nếu đã chuyển tiền nhưng đơn không PAID, cung cấp mã đơn/mã tham chiếu cho hỗ trợ đối soát.

Trong Swagger, nhập Bearer token bằng Authorize rồi dùng nhóm Membership theo thứ tự trên. Webhook cần chữ ký HMAC thật; gửi JSON từ Swagger mà thiếu chữ ký sẽ bị từ chối.

Phạm vi hiện tại chưa gồm renew/upgrade khi gói còn hạn, hủy đơn qua API, hoàn tiền tự động, hóa đơn VAT, tiêu hao quota AI, đối soát tự động hoặc thông báo/outbox. Kiểm thử trên MySQL và webhook SePay thực tế trong môi trường staging trước khi dùng thanh toán thật.
