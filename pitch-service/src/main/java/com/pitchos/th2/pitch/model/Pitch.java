package com.pitchos.th2.pitch.model;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public class Pitch {
    private Long id;

    @NotBlank(message = "Ten san khong duoc de trong")
    @Size(min = 3, max = 150, message = "Ten san phai tu 3 den 150 ky tu")
    private String name;

    @NotBlank(message = "Loai san khong duoc de trong")
    @Pattern(regexp = "^(san_5|san_7|san_10)$", message = "Loai san chi nhan: san_5, san_7, san_10")
    private String pitchType;

    @NotNull(message = "Gia thue theo gio khong duoc de trong")
    @DecimalMin(value = "50000.00", message = "Gia thue toi thieu la 50,000 VND/gio")
    @DecimalMax(value = "10000000.00", message = "Gia thue toi da la 10,000,000 VND/gio")
    private BigDecimal pricePerHour;

    @NotBlank(message = "Dia chi khong duoc de trong")
    @Size(min = 5, max = 255, message = "Dia chi phai tu 5 den 255 ky tu")
    private String address;

    @NotBlank(message = "Trang thai khong duoc de trong")
    @Pattern(regexp = "^(hoat_dong|bao_tri)$", message = "Trang thai chi nhan: hoat_dong hoac bao_tri")
    private String status;

    @Pattern(regexp = "^0\\d{9}$", message = "So dien thoai chu san phai gom 10 chu so bat dau bang 0")
    private String contactPhone;

    public Pitch() {
    }

    public Pitch(Long id, String name, String pitchType, BigDecimal pricePerHour,
                 String address, String status, String contactPhone) {
        this.id = id;
        this.name = name;
        this.pitchType = pitchType;
        this.pricePerHour = pricePerHour;
        this.address = address;
        this.status = status;
        this.contactPhone = contactPhone;
    }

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

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
}
