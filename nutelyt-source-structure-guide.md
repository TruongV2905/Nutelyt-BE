# NUTELYT Backend Source Structure Guide

## 1. Mục tiêu

Tài liệu này dùng để làm chuẩn cho AI khi tiếp tục phát triển source code backend, nhằm giữ nguyên kiến trúc, naming convention, coding style và cách tổ chức hiện tại của project.

AI phải ưu tiên **bám theo cấu trúc hiện có**, không tự ý đổi kiến trúc, đổi tên package hoặc đưa thêm pattern mới nếu chưa được yêu cầu.

---

## 2. Base package

```text
com.nqt.nutelyt_be
```

---

## 3. Cấu trúc source chuẩn

```text
src/
└── main/
    ├── java/
    │   └── com/
    │       └── nqt/
    │           └── nutelyt_be/
    │               ├── config/
    │               ├── constant/
    │               ├── controller/
    │               ├── entity/
    │               ├── exception/
    │               ├── mapper/
    │               │   ├── các MapStruct mapper theo domain
    │               │   └── ExcelRowMapper.java
    │               ├── model/
    │               │   ├── request/
    │               │   └── response/
    │               ├── repository/
    │               ├── security/
    │               ├── service/
    │               │   ├── interfaces/
    │               │   └── implement/
    │               ├── specification/
    │               ├── utils/
    │               │   ├── ExcelUtil.java
    │               │   ├── IdGenerator.java
    │               │   └── PageUtil.java
    │               └── validator/
    │
    └── resources/
        └── application.yaml
```

---

## 4. Trách nhiệm từng package

### `config/`

Chứa các class cấu hình ứng dụng và hạ tầng.

Bao gồm các nhóm cấu hình như:

- Spring Security
- JWT
- Redis
- CORS
- OpenAPI / Swagger
- Configuration Properties

Không đặt business logic trong package này.

---

### `constant/`

Chứa:

- Enum
- Error code
- Các constant dùng chung

Không đặt logic truy cập database hoặc nghiệp vụ trong package này.

---

### `controller/`

Chứa REST Controller.

Controller chỉ chịu trách nhiệm:

- Nhận HTTP request
- Validate request
- Gọi service
- Trả response

Controller phải mỏng.

Không đặt business logic trực tiếp trong controller.

Quy ước mô tả OpenAPI/Swagger trong controller:

- Mỗi controller phải có `@Tag(name = ..., description = ...)` để gom nhóm và mô tả phạm vi API.
- Mỗi endpoint phải có `@Operation(summary = ..., description = ...)`.
- `summary` là câu lệnh ngắn mô tả hành động, ví dụ `Create a health goal`.
- `description` phải nêu kết quả nghiệp vụ, điều kiện quan trọng và quyền bắt buộc nếu có; không mô tả chi tiết implementation.
- Dùng `@Parameter(description = ..., required = true)` cho path variable, file upload hoặc tham số không tự giải thích rõ.
- DTO phân trang nhận bằng `@ModelAttribute` phải thêm `@ParameterObject` để Swagger hiển thị từng query parameter.
- Chỉ đặt `@SecurityRequirement(name = "api")` cho controller hoặc endpoint thực sự yêu cầu Bearer JWT; không đặt cho public authentication endpoint.
- Nội dung mô tả phải nhất quán với HTTP method, status code, validation và `@PreAuthorize` thực tế.

Mẫu controller:

```java
@RestController
@RequestMapping("/api/domain-items")
@SecurityRequirement(name = "api")
@Tag(
        name = "Domain Items",
        description = "APIs for browsing and administering domain items"
)
public class DomainItemController {

    @Operation(
            summary = "Get a domain item",
            description = "Returns one domain item by its identifier"
    )
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<DomainItemResponse>> getById(
            @Parameter(description = "Domain-item identifier", required = true)
            @PathVariable UUID id
    ) {
        // Delegate to service and wrap the response.
    }
}
```

Luồng:

```text
HTTP Request
    ↓
Controller
    ↓
Service
```

---

### `entity/`

Chứa JPA Entity đại diện cho dữ liệu database.

Quy ước:

- Dùng `@Entity`
- Dùng `@Table`
- ID ưu tiên UUID
- Enum lưu bằng `@Enumerated(EnumType.STRING)`
- Dùng Lombok theo style hiện tại
- Dùng `@FieldDefaults(level = AccessLevel.PRIVATE)`
- Không đặt validation của request trong Entity nếu validation đó thuộc input API

Entity chỉ đại diện cho domain/database state.

---

### `exception/`

Chứa cơ chế xử lý exception chung.

Quy ước:

- Business error dùng custom exception
- Error phải map qua `ErrorCode`
- Không throw `RuntimeException` với message tùy ý nếu đã có `ErrorCode`
- Global exception handler chịu trách nhiệm chuẩn hóa error response

Luồng:

```text
Business Error
    ↓
GlobalException
    ↓
GlobalExceptionHandler
    ↓
APIResponse
```

---

### `mapper/`

Chứa MapStruct mapper theo domain và các mapping contract dùng chung.

Quy ước:

```java
@Mapper(componentModel = "spring")
```

Mapper chịu trách nhiệm chuyển đổi:

```text
Request DTO
    ↓
Entity

Entity
    ↓
Response DTO
```

Không đặt business logic phức tạp trong mapper.

`ExcelRowMapper<T>` là functional interface dành riêng cho import Excel. Interface này chỉ chuyển một `Row` thành object đích dựa trên `DataFormatter` và header map; validation nghiệp vụ của từng domain vẫn phải nằm trong service tương ứng.

---

### `model/request/`

Chứa request DTO nhận dữ liệu từ client.

Đây là nơi đặt:

- `@NotNull`
- `@NotBlank`
- `@Size`
- `@Email`
- `@Pattern`
- Custom validator

Validation của input API phải ưu tiên đặt tại request DTO.

Quy ước validation message:

- `ErrorCode` là nguồn duy nhất chứa validation error message trả cho client.
- Constraint phải dùng compile-time key từ `ErrorCode.Key`, ví dụ `message = ErrorCode.Key.DATA_INVALID`.
- Không hard-code message hiển thị trực tiếp trong request DTO hoặc validator.
- `GlobalExceptionHandler` ánh xạ key về `ErrorCode` rồi lấy message bằng `getMessage()`.
- Chi tiết validation được trả trong `result` theo định dạng `<field>: <ErrorCode.message>`.

---

### `model/response/`

Chứa response DTO trả cho client.

Mọi API response phải tuân theo response wrapper chung của project.

Không expose trực tiếp Entity ra ngoài API nếu không cần thiết.

---

### `repository/`

Chứa Spring Data JPA Repository.

Quy ước:

```java
JpaRepository<Entity, UUID>
```

Repository chỉ chịu trách nhiệm truy cập dữ liệu.

Không đặt business logic trong repository.

---

### `security/`

Chứa các thành phần liên quan đến authentication và authorization.

Ví dụ nhóm trách nhiệm:

- Authentication Entry Point
- Access Denied Handler
- JWT helper/service
- Security-related utilities

Không đặt logic nghiệp vụ domain trong package này.

---

### `service/interfaces/`

Chứa interface của service.

Quy ước:

- Interface service có prefix `I`
- Khai báo contract của business layer
- Không chứa implementation

---

### `service/implement/`

Chứa implementation của service.

Đây là nơi xử lý business logic chính.

Luồng chuẩn:

```text
Controller
    ↓
Service Interface
    ↓
Service Implementation
    ↓
Repository / Mapper
```

---

### `specification/`

Chứa JPA Specification phục vụ:

- Search
- Filter
- Dynamic query
- Điều kiện truy vấn linh hoạt

Không đặt logic ngoài phạm vi query/filter tại đây.

---

### `utils/`

Chứa helper hoặc utility stateless dùng chung.

Ví dụ:

- ID generation
- String helper
- Date helper
- Tạo `Pageable` thống nhất bằng `PageUtil`
- Đọc và chuẩn hóa file Excel bằng `ExcelUtil`

Không dùng utils để chứa business logic.

Quy ước cho các utility hiện tại:

- `PageUtil` chỉ dùng `model.request.PageRequest` và `constant.SortDirection` của project; không phụ thuộc kiểu phân trang hoặc sort nội bộ của Hibernate.
- Service phải truyền sort field phù hợp với entity khi sort mặc định của request không tồn tại trong domain đó.
- `ExcelUtil` chịu trách nhiệm kiểm tra file `.xlsx`/`.xls`, mở workbook, chọn sheet theo `sheetNumber` (đếm từ 1, mặc định 1), chuẩn hóa header, evaluate formula và duyệt các data row của sheet được chọn.
- Endpoint import nhận `ExcelImportRequest` qua `@ParameterObject @ModelAttribute @Valid`; DTO giữ `sheetNumber` mặc định 1 và validate tối thiểu 1. Service truyền số sheet xuống `ExcelUtil.readExcel(file, sheetNumber, requiredHeaders, mapper)`; utility kiểm tra giới hạn tổng số sheet. Overload cũ không có số sheet vẫn đọc sheet đầu tiên.
- Domain service khai báo danh sách header bắt buộc rồi truyền một `ExcelRowMapper<T>` cho `ExcelUtil.readExcel(...)`.
- Mapper row được phép trả `null` để bỏ qua dòng trống.
- Lỗi cấu trúc/đọc file phải dùng `GlobalException(ErrorCode.DATA_INVALID, message)`; không để exception của Apache POI lộ trực tiếp ra API.
- Parse field, Jakarta Validation, kiểm tra trùng dữ liệu và persistence vẫn thuộc service của domain, không đưa vào `ExcelUtil`.

Luồng import chuẩn:

```text
MultipartFile
    ↓
ExcelUtil (file/header/workbook)
    ↓
ExcelRowMapper<T> (row → request DTO)
    ↓
Domain Service (validation/business rules)
    ↓
Mapper / Repository
```

---

### `validator/`

Chứa custom Jakarta Validation.

Quy ước:

```text
Custom Annotation
        ↓
ConstraintValidator
```

Validator dùng để validate input, không truy cập business service nếu không thực sự cần thiết.

---

## 5. Quy ước Security

Project sử dụng:

```text
Spring Security
OAuth2 Resource Server
JWT
```

Luồng:

```text
Request
    ↓
Spring Security
    ↓
Public endpoint?
    ├── YES → permitAll()
    │
    └── NO
         ↓
    Bearer JWT
         ↓
    JwtDecoder
         ↓
    Verify signature
         ↓
    Validate expiration
         ↓
    Validate issuer/audience nếu cấu hình
         ↓
    JwtAuthenticationConverter
         ↓
    role / scope
         ↓
    GrantedAuthority
         ↓
    Authentication
         ↓
    @PreAuthorize
```

Quy ước:

- Public endpoint lấy từ configuration
- Public endpoint dùng `permitAll()`
- Endpoint còn lại dùng `authenticated()`
- Không tự viết JWT filter nếu Spring OAuth2 Resource Server đã xử lý
- `JwtDecoder` chịu trách nhiệm verify JWT
- JWT role được convert thành `ROLE_xxx`
- JWT scope được convert thành `SCOPE_xxx`
- Phân quyền nghiệp vụ dùng `@PreAuthorize`
- Authentication failure trả `401`
- Authorization failure trả `403`

---

## 6. Quy ước JWT

Nếu dùng HMAC:

```text
Auth Service / Backend
    ↓
sign JWT bằng secret
    ↓
Client gửi Bearer token
    ↓
Resource Server
    ↓
JwtDecoder verify bằng cùng secret
```

JWT nên có các claim cần thiết như:

```text
sub
role
scope
iat
exp
iss
aud
```

Không viết hàm verify JWT thủ công cho mỗi request nếu đã dùng `JwtDecoder`.

---

## 7. Quy ước Response

Mọi endpoint phải dùng response wrapper chung.

Không trả trực tiếp:

```java
return entity;
```

Ưu tiên:

```text
Service Result
    ↓
Response DTO
    ↓
APIResponse<T>
```

Error response phải đi qua global exception handling.

---

## 8. Quy ước Validation

Request validation thuộc DTO.

Jakarta Validation và business exception dùng `ErrorCode` theo hai cách khác nhau:

```text
Jakarta Validation failure
    -> constraint message chứa ErrorCode.Key
    -> GlobalExceptionHandler ánh xạ key về ErrorCode
    -> ErrorCode.VALIDATION_ERROR ở cấp API
    -> field + ErrorCode.message trong result

Business failure
    -> GlobalException(ErrorCode)
    -> GlobalExceptionHandler
```

Không hard-code nội dung message trong constraint. Do annotation chỉ nhận compile-time constant, phải dùng các hằng trong `ErrorCode.Key` thay vì gọi `ErrorCode.getMessage()` trực tiếp.

Ví dụ:

```text
Request JSON
    ↓
Request DTO
    ↓
Jakarta Validation
    ↓
Service
```

Với enum:

- Entity nên dùng enum thật
- DTO có thể dùng String nếu cần custom enum validation message
- Mapper chuyển từ String sang Enum sau khi validation thành công

Không dùng `@Enumerated` trên field kiểu `String`.

---

## 9. Quy ước Lombok

Ưu tiên constructor injection.

Không dùng:

```java
@Autowired
private SomeService service;
```

Ưu tiên:

```java
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
```

Không lạm dụng `@Data` cho Entity nếu không cần thiết.

---

## 10. Quy ước MapStruct

Mapper dùng:

```java
@Mapper(componentModel = "spring")
```

Không tự viết mapping thủ công trong service nếu MapStruct có thể xử lý rõ ràng.

Nếu cần custom conversion, tạo method helper trong mapper.

---

## 11. Quy ước Database

Database chính:

```text
MySQL
```

JPA / Hibernate dùng:

```text
Spring Data JPA
```

Entity enum phải lưu bằng:

```java
@Enumerated(EnumType.STRING)
```

Không dùng ordinal cho enum nếu không có lý do đặc biệt.

---

## 12. Quy ước Redis

Redis dùng cho các loại dữ liệu tạm thời như:

- Cache
- OTP
- Refresh token
- Token blacklist
- Temporary state

Redis configuration nằm trong:

```text
config/
```

Business service sử dụng Redis thông qua bean/service được cấu hình sẵn.

Không tạo Redis connection thủ công trong business logic.

---

## 13. Quy ước Exception

Business error phải dùng:

```text
ErrorCode
    ↓
GlobalException
    ↓
GlobalExceptionHandler
```

Không tự trả response lỗi trong service.

Không bắt exception rồi bỏ qua.

Không expose stacktrace hoặc internal exception message trực tiếp cho client.

---

## 14. Quy ước phân lớp

Luồng chuẩn:

```text
HTTP Request
      ↓
Controller
      ↓
Request DTO
      ↓
Validation
      ↓
Service Interface
      ↓
Service Implementation
      ↓
Mapper / Repository / Specification
      ↓
Entity
      ↓
Database
```

Response:

```text
Database
   ↓
Entity
   ↓
Mapper
   ↓
Response DTO
   ↓
APIResponse<T>
   ↓
Client
```

---

## 15. Quy tắc bắt buộc khi AI sửa hoặc tạo code

AI phải:

- Giữ nguyên base package hiện tại
- Giữ nguyên package structure
- Không đổi kiến trúc nếu chưa được yêu cầu
- Không đổi naming convention hiện tại
- Không tự thêm pattern mới không cần thiết
- Không xóa code reusable hiện có
- Tái sử dụng config, mapper, validator, exception đã có
- Controller phải mỏng
- Business logic phải nằm trong service
- Repository chỉ xử lý persistence
- DTO request dùng cho input
- DTO response dùng cho output
- Entity không trả trực tiếp ra API nếu có response DTO
- Security phải tiếp tục dùng Spring Security + OAuth2 Resource Server
- JWT verify qua `JwtDecoder`
- Authorization dùng role/scope và `@PreAuthorize`
- Validation phải đi qua Jakarta Validation
- Error phải đi qua global exception handler
- Response phải tuân theo wrapper chung
- Code mới phải tương thích Java 21 và Spring Boot 4.x
- Ưu tiên constructor injection
- Không dùng field injection
- Không tạo code trùng chức năng với component đã tồn tại
- Khi tạo mới, sửa hoặc nâng cấp chức năng/API, bắt buộc cập nhật trực tiếp `nutelyt-health-domain-guide.md` trong cùng thay đổi theo mục 15.1 dưới đây; cập nhật quy ước kỹ thuật dùng chung trong source-structure guide khi cần.

### 15.1. Tài liệu nghiệp vụ và hướng dẫn sử dụng API bắt buộc

`nutelyt-health-domain-guide.md` (NUTELYT Health Domain and Onboarding Guide) là nơi tập trung mô tả nghiệp vụ và cách sử dụng API của ứng dụng, bao gồm cả module mới như membership/thanh toán, không chỉ health catalog hoặc onboarding.

Mỗi chức năng mới phải có mục riêng trong guide này. Khi thay đổi chức năng hiện có, sửa đúng mục tương ứng để mô tả phản ánh hành vi hiện tại. Người đọc phải hiểu cách tích hợp API ngay trong guide, không cần tìm controller/service hoặc tài liệu rời để biết request và response.

Nội dung tối thiểu cần bổ sung:

1. Mục đích nghiệp vụ, điều kiện sử dụng, quy tắc validation, chuyển trạng thái và các trường hợp bị từ chối.
2. Danh sách endpoint gồm HTTP method, URL, chức năng, yêu cầu JWT/role hoặc phương thức xác thực riêng.
3. Path/query/header/body: field bắt buộc và tùy chọn, kiểu/giá trị hợp lệ, mặc định, giới hạn, cách xử lý null/rỗng khi có ý nghĩa.
4. Ví dụ gọi API thực tế bằng cURL hoặc HTTP request, body JSON và response mẫu đúng `APIResponse`/`PageResponse`; giải thích vị trí dữ liệu trong `result` và các field quan trọng.
5. HTTP status và tình huống lỗi thường gặp, cách client xử lý; phân biệt tên `ErrorCode` nội bộ với trường `code` thực sự trả về.
6. Thứ tự frontend gọi API để hoàn thành luồng, cách kiểm tra kết quả và điều kiện dừng polling nếu có.
7. Biến môi trường cần cấu hình và điều kiện chuẩn bị dữ liệu/tích hợp. Ví dụ chỉ dùng placeholder, không ghi secret/token/thông tin tài khoản thật.
8. Phạm vi đã triển khai và phần chưa hỗ trợ; không mô tả kế hoạch tương lai như API đã tồn tại.

Tài liệu chuyên sâu trong `docs/` được dùng bổ sung cấu hình, vận hành hoặc tích hợp provider. **Chỉ tạo file trong `docs/` hoặc chèn một link sang file khác không thay thế yêu cầu cập nhật nội dung nghiệp vụ/API trực tiếp trong `nutelyt-health-domain-guide.md`.** Swagger annotation cũng không thay thế hướng dẫn này. Nếu cùng thông tin xuất hiện ở nhiều tài liệu, phải giữ nhất quán.

Trước khi hoàn tất thay đổi, đối chiếu tài liệu với controller, request/response DTO, service, security và configuration thực tế. Source-structure guide chỉ giữ quy ước viết code/tài liệu dùng chung; business rule cụ thể và ví dụ sử dụng thuộc health-domain guide.

---

## 16. Prompt chuẩn cho AI

Khi yêu cầu AI phát triển thêm source code, có thể dùng prompt sau:

```text
You are modifying an existing Spring Boot backend project.

You MUST preserve the current architecture, package structure,
coding conventions, security flow, exception handling,
validation strategy and response format.

Base package:
com.nqt.nutelyt_be

Use the existing packages:

config
constant
controller
entity
exception
mapper
model/request
model/response
repository
security
service/interfaces
service/implement
specification
utils
validator

Rules:

- Java 21
- Spring Boot 4.x
- Spring Security
- OAuth2 Resource Server
- JWT
- Spring Data JPA
- MySQL
- Redis
- Lombok
- MapStruct
- Jakarta Validation

Architecture:

Controller
-> Service Interface
-> Service Implementation
-> Repository / Mapper / Specification
-> Entity

Controller must stay thin.
Business logic belongs in service implementation.
Persistence logic belongs in repository.
Input validation belongs in request DTO.
Output must use response DTO and the existing API response wrapper.
Business exceptions must use the existing ErrorCode and global exception handling mechanism.
JWT verification must use JwtDecoder.
JWT role/scope must be converted to GrantedAuthority.
Authorization must use Spring Security and @PreAuthorize.
Do not create a custom JWT filter unless explicitly requested.
Do not rename packages or introduce a new architecture unless explicitly requested.
Reuse existing utilities, validators, configs, mappers and security components whenever possible.
```

---

## 17. Nguyên tắc quan trọng nhất

Khi AI viết code mới:

```text
KHÔNG thiết kế lại toàn bộ project.

KHÔNG tự tạo một kiến trúc khác.

KHÔNG đổi convention đang có.

CHỈ mở rộng dựa trên cấu trúc hiện tại.
```

Mục tiêu là để toàn bộ source code được phát triển thống nhất như cùng một người viết.

---

## 18. Quy tắc sử dụng `generate.sh`

Project có file `generate.sh` dùng để tạo **bộ khung cấu trúc cho một domain/feature mới** theo đúng convention của source hiện tại.

AI phải ưu tiên sử dụng generator này trước khi tự tạo thủ công các file có cùng mục đích.

### Cú pháp

```bash
chmod +x generate.sh
./generate.sh EntityName table_name
```

Trong đó:

- `EntityName` là tên domain/entity theo PascalCase.
- `table_name` là tên bảng database mong muốn và nên truyền rõ ràng để tránh generator tự đoán sai số nhiều/số ít.
- Nếu không truyền `table_name`, generator dùng tên entity chuyển sang `snake_case`.

Ví dụ tổng quát:

```bash
./generate.sh DomainName domain_table
```

### Generator tạo ra

```text
entity/
    <EntityName>.java

repository/
    <EntityName>Repository.java

model/request/
    <EntityName>Request.java

model/response/
    <EntityName>Response.java

mapper/
    <EntityName>Mapper.java

service/interfaces/
    I<EntityName>.java

service/implement/
    <EntityName>Service.java

controller/
    <EntityName>Controller.java
```

Generator chỉ tạo **structural boilerplate**, không tự quyết định business fields, API operations hoặc business rules.

### Sau khi chạy generator, AI phải tiếp tục hoàn thiện

AI phải đọc yêu cầu nghiệp vụ rồi chỉnh các file vừa generate theo đúng trách nhiệm:

```text
Entity
→ domain/database fields

Request DTO
→ client input + Jakarta Validation

Response DTO
→ dữ liệu được phép expose

Mapper
→ DTO ↔ Entity mapping

Service Interface
→ business contract

Service Implementation
→ business logic

Controller
→ HTTP endpoints + APIResponse wrapper
```

### AI không được làm sau khi dùng generator

Không được:

- Đổi `controller/` thành `api/`.
- Đổi `service/interfaces/` và `service/implement/` sang structure khác.
- Dùng field injection `@Autowired`.
- Thêm `@CrossOrigin` vào từng controller vì CORS đã cấu hình global.
- Dùng `Long` ID mặc định nếu source hiện tại đang chuẩn hóa UUID.
- Tạo custom JWT filter chỉ vì thêm một feature nghiệp vụ.
- Đặt validation request vào Entity.
- Trả Entity trực tiếp ra API nếu feature có response DTO.
- Bỏ qua `APIResponse<T>`.
- Tạo exception format riêng thay cho `ErrorCode` + global exception handling.
- Ghi đè file đang tồn tại mà không kiểm tra.

### Hành vi an toàn của generator

`generate.sh` phải **skip file đã tồn tại** thay vì ghi đè. Vì vậy AI không được xóa file cũ để ép generator tạo lại, trừ khi người dùng yêu cầu rõ ràng.

### Khi nào không cần chạy generator

Không dùng `generate.sh` khi công việc chỉ là:

- sửa một class hiện có;
- thêm một method vào service/controller hiện có;
- thêm config;
- thêm enum/constant;
- thêm validator;
- sửa security;
- sửa exception handling;
- thêm utility chung;
- thay đổi infrastructure.

Generator chỉ dùng khi bắt đầu một **domain/feature structure mới** cần bộ khung nhiều layer.

### Workflow AI bắt buộc khi tạo feature mới

```text
1. Kiểm tra feature/domain đã tồn tại chưa
        ↓
2. Nếu chưa tồn tại và cần full layer
        ↓
3. Chạy ./generate.sh EntityName table_name
        ↓
4. Không thay đổi package structure được generate
        ↓
5. Bổ sung fields / validation
        ↓
6. Bổ sung mapper
        ↓
7. Khai báo service contract
        ↓
8. Viết business logic trong service implementation
        ↓
9. Tạo endpoint mỏng trong controller
        ↓
10. Dùng APIResponse + GlobalException + ErrorCode
        ↓
11. Nếu cần quyền, dùng @PreAuthorize theo Security hiện tại
        ↓
12. Compile/test và sửa lỗi mà không phá convention
```

### Quy tắc khi AI được yêu cầu “tạo CRUD”

Khi người dùng yêu cầu CRUD cho một domain mới, AI không được tự tạo structure khác.

AI phải:

```text
generate.sh
   ↓
Entity
Repository
Request / Response
Mapper
Service Interface
Service Implementation
Controller
```

Sau đó mới thêm CRUD methods vào các layer tương ứng.

Các phần search/filter nâng cao chỉ thêm vào `specification/` khi requirement thực sự cần.

---

## 19. Chỉ dẫn bổ sung cho AI về generator

Thêm các nguyên tắc sau vào instruction khi AI làm việc với repository:

```text
This repository contains a root-level generate.sh.

When creating a new domain/feature that requires the standard layered
structure, use generate.sh first instead of manually inventing files.

Usage:
./generate.sh EntityName table_name

The generator is the canonical source for:
- package placement
- basic class naming
- UUID entity identity
- repository type
- service interface/implementation placement
- controller placement
- request/response DTO placement
- mapper placement
- constructor injection style

After generation, fill the generated skeleton according to the business
requirements. Do not treat generated TODO comments as implementation.

Do not run the generator for small changes to existing features.
Do not overwrite or delete existing files just to regenerate them.
Do not move generated classes to a different architecture.
```
