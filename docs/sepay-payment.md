# Thanh toán Membership qua SePay

## Cấu hình

Điền biến trong `.env.example` vào `.env` (Spring đã import file này) hoặc môi trường deployment.
Không commit `.env`; không đặt secret, thông tin tài khoản thực vào Java/YAML/tài liệu.

- `SEPAY_ENABLED=true` sau khi đã cấu hình đầy đủ.
- `SEPAY_WEBHOOK_SECRET`: secret HMAC-SHA256 của webhook SePay, không phải API token.
- `SEPAY_BANK_ACCOUNT_NUMBER`: tài khoản ngân hàng nhận tiền.
- `SEPAY_BANK_CODE`: mã ngân hàng dùng cho QR.
- `SEPAY_BANK_ACCOUNT_NAME`: tên người/tổ chức nhận tiền.
- `SEPAY_BANK_GATEWAY`: giá trị `gateway` SePay gửi (ví dụ `MBBank`); có thể khác mã QR.
- `SEPAY_BANK_SUB_ACCOUNT`: để trống nếu dùng tài khoản thường; điền sub-account khi dùng tài khoản ảo.
- `SEPAY_ORDER_EXPIRATION_MINUTES=15`.
- `SEPAY_TIMESTAMP_TOLERANCE_SECONDS=300`.

Thiếu cấu hình hoặc tắt SePay: API tạo đơn và webhook trả 503, không nhận thanh toán không xác thực.
Các biến DB, Redis, JWT, admin hiện có cũng nằm trong `.env.example`; không ghi đè `.env` đang dùng.

Trên SePay:

1. Liên kết tài khoản nhận tiền tương ứng các biến trên.
2. Tạo webhook POST JSON tới `https://<backend>/api/payments/sepay/webhook`.
3. Chọn HMAC-SHA256; dùng cùng secret với backend. Endpoint không yêu cầu JWT.
4. Cấu hình mã thanh toán `MEM` + 20 ký tự hex viết hoa (`MEM[A-F0-9]{20}`), hoặc cho phép gửi webhook không có code để backend trích mã nguyên vẹn từ `content`.
5. Thử giao dịch trong môi trường kiểm thử, kiểm tra order, ledger và subscription trước khi dùng tài khoản thật.

HMAC dùng bytes gốc với chuỗi `{timestamp}.{raw_body}`, header `X-SePay-Signature: sha256=<hex>`
và `X-SePay-Timestamp` (Unix seconds). Backend chấp nhận độ lệch tối đa 300 giây mặc định.
Nguồn: [Xác thực SePay](https://developer.sepay.vn/vi/sepay-webhooks/xac-thuc).
QR dùng [endpoint được SePay hướng dẫn](https://developer.sepay.vn/vi/sepay-webhooks/tao-qr-va-form-thanh-toan).

## API cho frontend

### Khi webhook thử trả 401

Nếu response là `Missing SePay HMAC headers: configure HMAC-SHA256 authentication on the SePay webhook`, request đã đến backend nhưng thiếu `X-SePay-Signature` hoặc `X-SePay-Timestamp`. Trong cấu hình webhook SePay, chọn **HMAC-SHA256**, dùng cùng secret với `SEPAY_WEBHOOK_SECRET`, lưu rồi gửi thử lại. Chế độ không xác thực/API Key không tương thích endpoint HMAC hiện tại. Không tắt xác thực backend để thử thanh toán.

`Invalid SePay HMAC header format`: kiểm tra định dạng signature `sha256=<64 ký tự hex>` và timestamp Unix seconds. `SePay webhook timestamp is outside the allowed time window`: kiểm tra đồng hồ server, gửi request mới thay vì phát lại chữ ký cũ. `Invalid SePay webhook signature`: kiểm tra secret hai phía giống nhau và body không bị thay đổi sau khi ký. Không gửi secret trong log hoặc báo lỗi.

Khi đổi `.env`, khởi động lại backend. Tạo đơn mới nếu đơn cũ đã hết 15 phút; không phát lại giao dịch thiếu chữ ký để ép đơn thành PAID.

Tất cả endpoint membership yêu cầu `Authorization: Bearer <JWT>`; user lấy từ subject UUID.
Người dùng chỉ đọc đơn/lịch sử/biên nhận của mình. Response dùng `APIResponse`, dữ liệu trong `result`.

| Method | URL | Kết quả |
|---|---|---|
| POST | `/api/membership/orders` | Tạo đơn và hướng dẫn chuyển khoản, HTTP 201 |
| GET | `/api/membership/orders/{orderCode}` | Trạng thái đơn; hướng dẫn thanh toán khi còn PENDING |
| GET | `/api/membership/orders/{orderCode}/receipt` | Biên nhận đơn PAID; đơn chưa thanh toán trả 409 |
| GET | `/api/membership/me` | Gói hiện tại, quota AI/ngày, ngày bắt đầu/kết thúc |
| GET | `/api/membership/history?page=0&size=10` | Lịch sử đơn phân trang, tối đa 100 dòng/trang |

Body tạo đơn:

```json
{"planCode":"PREMIUM_MONTHLY"}
```

Chỉ dùng `planCode`; giá do backend xác định, bỏ qua `amount` nếu frontend gửi thêm.
`PREMIUM_MONTHLY`: 59.000 VND/1 tháng, `PREMIUM_YEARLY`: 590.000 VND/12 tháng.
`BASIC` miễn phí, không tạo order/subscription. Có Premium còn hạn: tạo đơn trả 409.

Response đơn có `orderCode`, `planCode`, `amount`, `currency`, `status`, `createdAt`, `expiresAt`, `paidAt`.
`paymentInstruction` chứa `paymentContent`, `bankAccountNumber`, `bankCode`, `bankAccountName`, `qrUrl`.
Frontend hiển thị QR và polling GET trạng thái; không có API client tự đánh dấu đã thanh toán.
Không trả QR/hướng dẫn khi đơn hết hạn. Lịch sử không kèm hướng dẫn thanh toán.

## Quy tắc xử lý

- Verify HMAC trước parse JSON. Tiền VND phải nguyên; ngày giao dịch theo `Asia/Ho_Chi_Minh`.
- Xác thực tiền vào, gateway, tài khoản và sub-account. Sai thông tin: ledger `REJECTED`.
- Ưu tiên `code`; nếu trống, trích đúng một mã nguyên vẹn từ `content`. Không rõ đơn: `ORDER_NOT_FOUND`.
- UNIQUE SePay transaction ID và insert/flush trước xử lý nghiệp vụ chống trùng trên nhiều instance.
- Khóa user rồi order: hai giao dịch khác nhau cũng không cấp hai subscription còn hiệu lực cho một user.
- Sai số tiền: `INVALID_AMOUNT`, giữ đơn PENDING. Đơn đã trả: `ORDER_ALREADY_PAID`.
- Đơn hết hạn tại lúc backend xử lý: `EXPIRED` và giao dịch `REJECTED`, kể cả webhook đến chậm dù đã chuyển tiền trước đó. Cần đối soát thủ công, không tự hoàn tiền.
- Tiền chuyển trước khi tạo đơn, đơn bị hủy, user không active hoặc đã có Premium: không cấp gói.
- Ledger SUCCESS, order PAID và subscription ACTIVE được commit/rollback cùng transaction.
- Thời hạn subscription cộng tháng lịch tại Việt Nam, không dùng cố định 30/365 ngày.
- Job mỗi phút cập nhật đơn/subscription hết hạn; API luôn kiểm tra hạn ngay cả khi job chưa chạy.
- Giao dịch hợp lệ về kỹ thuật nhưng sai nghiệp vụ vẫn trả 200 với `success: true`; lỗi database trả lỗi để SePay retry. Webhook trùng đã commit trả success.

## Dữ liệu nhạy cảm và phạm vi

Không lưu nguyên raw payload, description, accumulated, content hoặc headers chữ ký/secret.
Ledger giữ transaction ID, mã tham chiếu, gateway, mã đơn, số tiền, thời gian, trạng thái để đối soát.
Số tài khoản nhận tiền và tên người nhận chỉ trả trong hướng dẫn thanh toán cho chủ đơn.
Các cột `raw_payload`/`content` sẵn có vẫn giữ tương thích schema nhưng giao dịch mới để null.
Không tự xóa dữ liệu lịch sử đã tồn tại.

Schema theo cơ chế Hibernate `ddl-auto: update` hiện có. Cần giữ UNIQUE trên `order_code`,
`sepay_transaction_id`, `user_subscriptions.order_id`; không bỏ constraint khi triển khai.
Test tự động kiểm tra chữ ký, nghiệp vụ và API contract; không thay thế kiểm thử đồng thời trên MySQL
và một lượt webhook SePay thật trong môi trường staging.

Scope này là thanh toán và quyền membership. `dailyAiLimit` trả theo enum; chưa có AI endpoint để tích hợp tiêu hao quota.
Refund tự động, renew/upgrade, đối soát qua API SePay và thông báo/outbox chưa thuộc luồng này.
