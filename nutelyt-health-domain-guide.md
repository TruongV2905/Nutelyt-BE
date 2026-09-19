# NUTELYT Health Domain and Onboarding Guide

## 1. Mục tiêu

Tài liệu này chứa các quy tắc nghiệp vụ riêng của NUTELYT liên quan đến health catalog, đăng ký tài khoản và HealthProfile.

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
