package com.pitchos.th2.booking.model;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BookingModels {

    public static class PitchDTO {
        private Long id;
        private String name;
        private String pitchType;
        private BigDecimal pricePerHour;
        private String address;
        private String status;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getPitchType() { return pitchType; }
        public void setPitchType(String pitchType) { this.pitchType = pitchType; }
        public BigDecimal getPricePerHour() { return pricePerHour; }
        public void setPricePerHour(BigDecimal pricePerHour) { this.pricePerHour = pricePerHour; }
        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    public static class CreateBookingRequest {
        @NotNull(message = "userId khong duoc de trong")
        private Long userId;

        @NotNull(message = "pitchId khong duoc de trong")
        private Long pitchId;

        @NotNull(message = "startTime khong duoc de trong")
        private LocalDateTime startTime;

        @NotNull(message = "endTime khong duoc de trong")
        private LocalDateTime endTime;

        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Long getPitchId() { return pitchId; }
        public void setPitchId(Long pitchId) { this.pitchId = pitchId; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    }

    public static class BookingRecord {
        private Long id;
        private Long userId;
        private Long pitchId;
        private String pitchName;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private BigDecimal totalPrice;
        private String status;
        private String idempotencyKey;
        private Long paymentId;
        private String transactionCode;
        private LocalDateTime createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Long getPitchId() { return pitchId; }
        public void setPitchId(Long pitchId) { this.pitchId = pitchId; }
        public String getPitchName() { return pitchName; }
        public void setPitchName(String pitchName) { this.pitchName = pitchName; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
        public BigDecimal getTotalPrice() { return totalPrice; }
        public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getIdempotencyKey() { return idempotencyKey; }
        public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
        public Long getPaymentId() { return paymentId; }
        public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
        public String getTransactionCode() { return transactionCode; }
        public void setTransactionCode(String transactionCode) { this.transactionCode = transactionCode; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    public static class PaymentResponseDTO {
        private Long paymentId;
        private Long bookingId;
        private String status;
        private String transactionCode;
        private String message;

        public Long getPaymentId() { return paymentId; }
        public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
        public Long getBookingId() { return bookingId; }
        public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getTransactionCode() { return transactionCode; }
        public void setTransactionCode(String transactionCode) { this.transactionCode = transactionCode; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
