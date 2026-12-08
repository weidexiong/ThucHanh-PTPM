package com.pitchos.th2.pitch.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TH7 Yeu cau 4: Endpoint tra ve thong tin instance dang xu ly request
 * de kiem chung phan phoi tai (Load Balancing) giua 2 instance Pitch Service (:8082 & :8086).
 */
@RestController
@RequestMapping("/api/v1")
public class InstanceInfoController {

    @Value("${spring.application.name:th2-pitch-service}")
    private String serviceName;

    @Value("${pitchos.instance-id:pitch-1}")
    private String instanceId;

    @Value("${server.port:8082}")
    private String port;

    @GetMapping("/instance-info")
    public Map<String, Object> getInstanceInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("serviceName", serviceName.toUpperCase());
        info.put("instanceId", serviceName + ":" + instanceId);
        info.put("port", Integer.parseInt(port));
        return info;
    }
}
