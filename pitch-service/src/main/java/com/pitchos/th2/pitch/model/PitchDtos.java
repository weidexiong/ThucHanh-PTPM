package com.pitchos.th2.pitch.model;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class PitchDtos {

    /**
     * DTO cho PATCH /api/v1/pitches/{id} — chi validate cac truong duoc gui len (khong null).
     */
    public static class PitchPatchRequest {
        @Size(min = 3, max = 150, message = "Ten san phai tu 3 den 150 ky tu")
        private String name;

        @Pattern(regexp = "^(san_5|san_7|san_10)$", message = "Loai san chi nhan: san_5, san_7, san_10")
        private String pitchType;

        @DecimalMin(value = "50000.00", message = "Gia thue toi thieu la 50,000 VND/gio")
        @DecimalMax(value = "10000000.00", message = "Gia thue toi da la 10,000,000 VND/gio")
        private BigDecimal pricePerHour;

        @Size(min = 5, max = 255, message = "Dia chi phai tu 5 den 255 ky tu")
        private String address;

        @Pattern(regexp = "^(hoat_dong|bao_tri)$", message = "Trang thai chi nhan: hoat_dong hoac bao_tri")
        private String status;

        @Pattern(regexp = "^0\\d{9}$", message = "So dien thoai chu san phai gom 10 chu so bat dau bang 0")
        private String contactPhone;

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
        public String getContactPhone() { return contactPhone; }
        public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    }

    /**
     * Metadata phan trang chuan TH3 Giai doan 4.
     */
    public static class PageResponse<T> {
        private List<T> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;

        public PageResponse(List<T> content, int page, int size, long totalElements, int totalPages) {
            this.content = content;
            this.page = page;
            this.size = size;
            this.totalElements = totalElements;
            this.totalPages = totalPages;
        }

        public List<T> getContent() { return content; }
        public int getPage() { return page; }
        public int getSize() { return size; }
        public long getTotalElements() { return totalElements; }
        public int getTotalPages() { return totalPages; }
    }

    /**
     * Response phien ban v2 (/api/v2/pitches) — minh hoa API Evolution & HATEOAS (Giai doan 5 + Challenge 4).
     */
    public static class PitchV2Response {
        private Long id;
        private String name;
        private String pitchType;
        private Map<String, Object> pricing;
        private String address;
        private String status;
        private String contactPhone;
        private Map<String, String> _links;

        public static PitchV2Response from(Pitch p) {
            PitchV2Response dto = new PitchV2Response();
            dto.id = p.getId();
            dto.name = p.getName();
            dto.pitchType = p.getPitchType();
            dto.pricing = Map.of("pricePerHour", p.getPricePerHour(), "currency", "VND");
            dto.address = p.getAddress();
            dto.status = p.getStatus();
            dto.contactPhone = p.getContactPhone();
            dto._links = Map.of(
                    "self", "/api/v2/pitches/" + p.getId(),
                    "v1", "/api/v1/pitches/" + p.getId(),
                    "bookings", "/api/v1/pitches/" + p.getId() + "/bookings"
            );
            return dto;
        }

        public Long getId() { return id; }
        public String getName() { return name; }
        public String getPitchType() { return pitchType; }
        public Map<String, Object> getPricing() { return pricing; }
        public String getAddress() { return address; }
        public String getStatus() { return status; }
        public String getContactPhone() { return contactPhone; }
        public Map<String, String> get_links() { return _links; }
    }
}
