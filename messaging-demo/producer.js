const amqp = require("amqplib");

const RABBITMQ_URL = process.env.RABBITMQ_URL || "amqp://guest:guest@localhost:5672";
const QUEUE_NAME = "pitchos.booking.created";

async function publishBookingCreated() {
  const connection = await amqp.connect(RABBITMQ_URL);
  const channel = await connection.createChannel();
  await channel.assertQueue(QUEUE_NAME, { durable: true });

  const event = {
    event: "BookingCreated",
    bookingId: Number(process.argv[2] || 5001),
    userId: Number(process.argv[3] || 3),
    pitchId: Number(process.argv[4] || 1),
    pitchName: "San Bong Dai Hoc The Thao (San 5)",
    totalPrice: 450000,
    startTime: "2026-10-27T18:00:00",
    endTime: "2026-10-27T19:30:00",
    createdAt: new Date().toISOString(),
  };

  channel.sendToQueue(QUEUE_NAME, Buffer.from(JSON.stringify(event)), { persistent: true });
  console.log("[Booking Service - Producer] Da gui su kien BookingCreated len RabbitMQ:");
  console.log(JSON.stringify(event, null, 2));

  setTimeout(async () => {
    await channel.close();
    await connection.close();
    process.exit(0);
  }, 300);
}

publishBookingCreated().catch((err) => {
  console.error("[Producer ERROR] Khong ket noi duoc RabbitMQ:", err.message);
  console.error("Hay chay truoc: docker compose -f docker-compose.rabbitmq.yml up -d");
  process.exit(1);
});
