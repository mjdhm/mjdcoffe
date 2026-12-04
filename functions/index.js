const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID = "ai-studio-android-roastord-bcac5428-4c68-4856-9330-728c074d69d7";

exports.notifyAdminOnNewOrder = onDocumentCreated(
  {
    document: "Orders/{orderId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const order = event.data?.data();
    if (!order) return;

    const orderId = event.params.orderId;
    const customerName = order.customerName || "زبون";
    const shopPart = order.shopName ? ` (${order.shopName}${order.floor ? ` - طابق ${order.floor}` : ""})` : "";
    const summary = order.itemsSummary || "طلب جديد";
    const noteSuffix = order.note ? ` — ملاحظة: ${order.note}` : "";
    const title = `طلب جديد من ${customerName}${shopPart}`.slice(0, 100);
    const body = `${summary}${noteSuffix}`.slice(0, 300);

    await getMessaging().send({
      topic: "admin_orders",
      notification: { title, body },
      data: {
        type: "NEW_ORDER",
        orderId,
        title,
        body,
        isAdminAlert: "true",
      },
      android: {
        priority: "high",
        notification: { channelId: "cafe_orders_admin" },
      },
    });
  }
);

exports.notifyCustomerOnOrderStatusChange = onDocumentUpdated(
  {
    document: "Orders/{orderId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after || before.status === after.status) return;

    const orderId = event.params.orderId;
    const db = getFirestore(DATABASE_ID);
    const userSnap = await db.collection("Users").doc(after.userId).get();
    const fcmToken = userSnap.data()?.fcmToken;
    if (!fcmToken) return;

    const statusTitles = {
      CONFIRMED: "تم تأكيد طلبك",
      PREPARING: "جاري تحضير طلبك",
      READY: "طلبك جاهز للاستلام!",
      COMPLETED: "تم إتمام الطلب",
      CANCELLED: "تم إلغاء الطلب",
    };

    const statusBodies = {
      CONFIRMED: `تم تأكيد طلبك (${after.itemsSummary || ""}).`,
      PREPARING: "يقوم الباريستا بتحضير طلبك الآن.",
      READY: "طلبك جاهز للاستلام أو التوصيل إلى محلك!",
      COMPLETED: "تم تسليم الطلب. صحة وعافية!",
      CANCELLED: "تم إلغاء طلبك.",
    };

    const title = statusTitles[after.status] || `حالة الطلب: ${after.status}`;
    const baseBody = statusBodies[after.status] || `تم تحديث حالة طلبك إلى ${after.status}.`;
    const body = after.statusNote ? `${baseBody} — ${after.statusNote}` : baseBody;

    await getMessaging().send({
      token: fcmToken,
      notification: { title, body },
      data: {
        type: "ORDER_STATUS",
        orderId,
        title,
        body,
        isAdminAlert: "false",
      },
      android: {
        priority: "high",
        notification: { channelId: "cafe_updates_customer" },
      },
    });
  }
);

exports.dispatchAdminBroadcastNotification = onDocumentCreated(
  {
    document: "Notifications/{notificationId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const notif = event.data?.data();
    const notificationId = event.params.notificationId || "";
    if (!notif) return;

    // Forward ADMIN-targeted notifications (customer messages, order cancellations)
    // excluding NEW_ORDER which is dispatched by notifyAdminOnNewOrder above.
    if (notif.recipientId === "ADMIN") {
      if (notif.type === "NEW_ORDER") return;
      const title = notif.title || "تنبيه جديد للإدارة";
      const body = notif.body || "";
      await getMessaging().send({
        topic: "admin_orders",
        notification: { title, body },
        data: {
          type: notif.type || "ORDER_STATUS",
          orderId: notif.orderId || "",
          notificationId,
          title,
          body,
          isAdminAlert: "true",
        },
        android: {
          priority: "high",
          notification: { channelId: "cafe_orders_admin" },
        },
      });
      return;
    }

    if (notif.type !== "ADMIN_BROADCAST") return;

    const payload = {
      notification: {
        title: notif.title || "إعلان من المقهى",
        body: notif.body || "",
      },
      data: {
        type: notif.type,
        orderId: notif.orderId || "",
        notificationId,
        title: notif.title || "إعلان من المقهى",
        body: notif.body || "",
        isAdminAlert: "false",
      },
      android: {
        priority: "high",
        notification: { channelId: "cafe_updates_customer" },
      },
    };

    if (notif.recipientId === "ALL") {
      await getMessaging().send({ ...payload, topic: "customer_broadcasts" });
      return;
    }

    const db = getFirestore(DATABASE_ID);
    const userSnap = await db.collection("Users").doc(notif.recipientId).get();
    const fcmToken = userSnap.data()?.fcmToken;
    if (fcmToken) {
      await getMessaging().send({ ...payload, token: fcmToken });
    }
  }
);
