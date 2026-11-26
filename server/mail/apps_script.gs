// Waimzel mail relay. Paste into a new Google Apps Script project signed in as the sender Gmail.
// Script property MAIL_SECRET must equal the server's MAIL_WEBHOOK_SECRET. Deploy as Web app: Execute as Me, access Anyone.
function doPost(e) {
  var out = function (o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); };
  try {
    var d = JSON.parse(e.postData.contents);
    var secret = PropertiesService.getScriptProperties().getProperty("MAIL_SECRET");
    if (!secret || d.secret !== secret) return out({ ok: false, error: "forbidden" });
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(d.to || "") || !d.subject || !d.text || d.text.length > 2000) return out({ ok: false, error: "bad_request" });
    MailApp.sendEmail({ to: d.to, subject: String(d.subject).slice(0, 120), body: d.text, name: "Waimzel" });
    return out({ ok: true });
  } catch (err) { return out({ ok: false, error: "failed" }); }
}
