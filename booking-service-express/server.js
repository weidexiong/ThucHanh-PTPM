const express = require("express");

const app = express();
app.use(express.json());

// Bai 5 - Muc 1: Doc URL Provider tu bien moi truong (khong hard-code)
const PORT = Number(process.env.PORT || 8084);
const PITCH_SERVICE_URL = process.env.PITCH_SERVICE_URL || "http://localhost:8082";
const TIMEOUT_MS = Number(process.env.TIMEOUT_MS || 3000);
const MAX_RETRIES = Number(process.env.MAX_RETRIES || 3);
const RETRY_DELAY_MS = Number(process.env.RETRY_DELAY_MS || 300);

const bookings = [];
let nextId = 6001;

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function fetchPitchWithRetry(pitchId, delayMs) {
  const qs = delayMs > 0 ? `?delayMs=${delayMs}` : "";
  const url = `${PITCH_SERVICE_URL}/api/v1/pitches/${pitchId}${qs}`;

  for (let attempt = 1; attempt <= MAX_RETRIES; attempt++) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
    try {
      console.log(`[Express] GET ${url} (attempt ${attempt}/${MAX_RETRIES})`);
      const resp = await fetch(url, {
        headers: { Accept: "application/json" },
        signal: controller.signal,
      });
      clearTimeout(timer);

      if (resp.status === 404) {
        return { error: true, httpStatus: 404, status: "PITCH_NOT_FOUND", message: `Khong tim thay san bong id=${pitchId} tren Pitch Service` };
      }
      if (!resp.ok) {
        return { error: true, httpStatus: 502, status: "PROVIDER_ERROR", message: `Pitch Service tra loi HTTP ${resp.status}` };
      }
      const data = await resp.json();
      return { error: false, data };
    } catch (err) {
      clearTimeout(timer);
      if (err.name === "AbortError") {
        // Bai 4.2: Timeout 3s -> tra 504 Gateway Timeout
        return { error: true, httpStatus: 504, status: "GATEWAY_TIMEOUT", message: `Pitch Service phan hoi qua ${TIMEOUT_MS}ms (Timeout)` };
      }
      console.warn(`[Express RETRY ${attempt}/${MAX_RETRIES}] Loi ket noi Pitch Service: ${err.message}`);
      if (attempt === MAX_RETRIES) {
        // Bai 5 Muc 3: Fallback
        return { error: true, httpStatus: 503, status: "TEMPORARILY_UNAVAILABLE", message: `Pitch service is currently unavailable (da thu lai ${MAX_RETRIES} lan)` };
      }
      await sleep(RETRY_DELAY_MS);
    }
  }
}

app.get("/api/v1/health", (req, res) => {
  res.json({
    service: "th2-booking-service-express",
    framework: "Node.js + Express",
    status: "UP",
    pitchServiceUrl: PITCH_SERVICE_URL,
  });
});

app.get("/api/v1/bookings", (req, res) => {
  res.json(bookings);
});

app.post("/api/v1/bookings", async (req, res) => {
  const { userId, pitchId, startTime, endTime } = req.body || {};
  const delayMs = Number(req.query.delayMs || 0);

  if (!userId || !pitchId || !startTime || !endTime) {
    return res.status(400).json({ status: "BAD_REQUEST", message: "Thieu truong bat buoc: userId, pitchId, startTime, endTime" });
  }

  const start = new Date(startTime);
  const end = new Date(endTime);
  if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime()) || end <= start) {
    return res.status(400).json({ status: "BAD_REQUEST", message: "endTime phai sau startTime va dung dinh dang ISO-8601" });
  }

  // Goi Spring Boot Pitch Service qua HTTP/REST
  const result = await fetchPitchWithRetry(pitchId, delayMs);
  if (result.error) {
    return res.status(result.httpStatus).json({
      timestamp: new Date().toISOString(),
      httpStatus: result.httpStatus,
      status: result.status,
      message: result.message,
    });
  }

  const pitch = result.data;
  if (!pitch || Number(pitch.pricePerHour) <= 0) {
    return res.status(502).json({ status: "INVALID_PROVIDER_DATA", message: "Du lieu don gia tu Pitch Service khong hop le" });
  }
  if (String(pitch.status).toLowerCase() !== "hoat_dong") {
    return res.status(400).json({ status: "PITCH_MAINTENANCE", message: `San bong dang bao tri (status=${pitch.status})` });
  }

  const overlap = bookings.some(
    (b) =>
      b.pitchId === Number(pitchId) &&
      new Date(b.startTime) < end &&
      new Date(b.endTime) > start
  );
  if (overlap) {
    return res.status(400).json({ status: "TIME_SLOT_CONFLICT", message: "Khung gio nay da co nguoi dat" });
  }

  const minutes = (end - start) / 60000;
  const totalPrice = Number(((Number(pitch.pricePerHour) * minutes) / 60).toFixed(2));

  const record = {
    id: nextId++,
    userId: Number(userId),
    pitchId: Number(pitchId),
    pitchName: pitch.name,
    startTime,
    endTime,
    totalPrice,
    status: "cho_duyet",
    servedBy: "Node.js + Express",
    createdAt: new Date().toISOString(),
  };

  bookings.push(record);
  return res.status(201).json(record);
});

app.listen(PORT, () => {
  console.log(`[PitchOS TH2] Booking Service (Express) dang chay tai http://localhost:${PORT}`);
  console.log(`[PitchOS TH2] Ket noi Provider Pitch Service tai: ${PITCH_SERVICE_URL}`);
});
