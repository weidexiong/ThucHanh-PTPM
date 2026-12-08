package com.pitchos.th2.pitch.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class Pitch {
    private Long id;

    @NotBlank(message = "Ten san khong duoc de trong")
    private String name;

    @NotBlank(message = "Loai san khong duoc de trong (san_5, san_7, san_10)")
    private String pitchType;

    @NotNull(message = "Gia thue theo gio khong duoc de trong")
    @DecimalMin(value = "0.01", message = "Gia thue theo gio phai lon hon 0")
    private BigDecimal pricePerHour;

    @NotBlank(message = "Dia chi khong duoc de trong")
    private String address;

    @NotBlank(message = "Trang thai khong duoc de trong (hoat_dong, bao_tri)")
    private String status;

    public Pitch() {
    }

    public Pitch(Long id, String name, String pitchType, BigDecimal pricePerHour, String address, String status) {
        this.id = id;
        this.name = name;
        this.pitchType = pitchType;
        this.pricePerHour = pricePerHour;
        this.address = address;
        this.status = status;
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
}
