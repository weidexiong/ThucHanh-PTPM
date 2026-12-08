const amqp = require("amqplib");

const RABBITMQ_URL = process.env.RABBITMQ_URL || "amqp://guest:guest@localhost:5672";
const QUEUE_NAME = "pitchos.booking.created";

async function startNotificationConsumer() {
  const connection = await amqp.connect(RABBITMQ_URL);
  const channel = await connection.createChannel();
  await channel.assertQueue(QUEUE_NAME, { durable: true });

  console.log(`[Notification Service - Consumer] Dang lang nghe queue "${QUEUE_NAME}"...`);

  channel.consume(QUEUE_NAME, (msg) => {
    if (!msg) return;
    const payload = JSON.parse(msg.content.toString());
    console.log("--------------------------------------------------");
    console.log("New booking received:");
    console.log(`  Event       = ${payload.event}`);
    console.log(`  Booking ID  = ${payload.bookingId}`);
    console.log(`  User ID     = ${payload.userId}`);
    console.log(`  Pitch ID    = ${payload.pitchId} (${payload.pitchName})`);
    console.log(`  Total Price = ${payload.totalPrice} VND`);
    console.log(`  Time Slot   = ${payload.startTime} -> ${payload.endTime}`);
    console.log("--------------------------------------------------");
    channel.ack(msg);
  });
}

startNotificationConsumer().catch((err) => {
  console.error("[Consumer ERROR] Khong ket noi duoc RabbitMQ:", err.message);
  console.error("Hay chay truoc: docker compose -f docker-compose.rabbitmq.yml up -d");
  process.exit(1);
});
