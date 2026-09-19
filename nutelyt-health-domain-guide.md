# NUTELYT Health Domain and Onboarding Guide

## 1. Mục tiêu

Tài liệu này chứa các quy tắc nghiệp vụ riêng của NUTELYT liên quan đến health catalog, đăng ký tài khoản và HealthProfile.

Quy tắc kiến trúc, package, security, validation, response và generator nằm trong `nutelyt-source-structure-guide.md`. Không đưa business rule cụ thể trở lại source-structure guide.

---

## 2. Health catalog

Ba domain sau là health catalog dùng chung:

- `Diet`
- `HealthGoal`
- `MedicalCondition`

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
```

Quy tắc:

- `heightCm` và `weightKg` phải dương.
- `activityLevel` phải qua `EnumValidator`.
- `healthGoalId` bắt buộc tồn tại và có `isActive = true`.
- Nếu có `dietId`, Diet phải tồn tại và active.
- Nếu có `medicalConditionIds`, mọi ID phải tồn tại và active.
- Bỏ qua `dietId` phải lưu `diet = null`.
- Bỏ qua hoặc gửi danh sách rỗng `medicalConditionIds` phải lưu collection rỗng.
- User và HealthProfile phải được lưu trong cùng transaction.
- Client chỉ gửi UUID; service phải resolve catalog từ repository, không tin name/code do client gửi.

Frontend lấy lựa chọn qua các endpoint public:

```text
GET /api/diets/active
GET /api/health-goals/active
GET /api/medical-conditions/active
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
