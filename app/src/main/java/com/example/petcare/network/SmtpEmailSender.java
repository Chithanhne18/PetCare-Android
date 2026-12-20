package com.example.petcare.network;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import com.example.petcare.BuildConfig;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Gửi email OTP khôi phục mật khẩu thật qua giao thức SMTP (hỗ trợ TLS cổng 465 và STARTTLS cổng 587)
 * bằng Java thuần trên luồng nền. Khóa tài khoản gửi được đọc từ local.properties -> BuildConfig
 * để không đưa mật khẩu SMTP lên kho mã nguồn công khai.
 */
public class SmtpEmailSender {

    private static final String TAG = "PetCareSMTP";
    private static final int TIMEOUT_MS = 15_000;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess();
        void onError(String message);
    }

    public static boolean isConfigured() {
        return !BuildConfig.SMTP_HOST.trim().isEmpty()
                && BuildConfig.SMTP_PORT > 0
                && !BuildConfig.SMTP_USER.trim().isEmpty()
                && !BuildConfig.SMTP_PASS.trim().isEmpty();
    }

    public static void sendTempPasswordEmail(String recipientEmail, String fullName, String username,
                                             String tempPassword, Callback callback) {
        if (!isConfigured()) {
            MAIN_HANDLER.post(() -> callback.onError(
                    "Chưa cấu hình email gửi (SMTP_USER / SMTP_PASS) trong file local.properties."
            ));
            return;
        }
        String host = BuildConfig.SMTP_HOST.trim();
        int port = BuildConfig.SMTP_PORT;
        String user = BuildConfig.SMTP_USER.trim();
        // Bỏ khoảng trắng nếu người dùng dán mật khẩu ứng dụng Gmail dạng "abcd efgh ijkl mnop"
        String pass = BuildConfig.SMTP_PASS.replaceAll("\\s+", "");

        String safeName = escapeHtml((fullName == null || fullName.trim().isEmpty()) ? "bạn" : fullName.trim());
        String safeUser = escapeHtml(username == null ? "" : username.trim());
        String safeTemp = escapeHtml(tempPassword == null ? "" : tempPassword.trim());
        String subject = "[PetCare] Mật khẩu tạm khôi phục tài khoản";
        String htmlBody = "<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:20px;background:#f0f9ff;font-family:Arial,sans-serif;color:#0f172a;'>"
                + "<div style='max-width:480px;margin:0 auto;background:#ffffff;border-radius:12px;border:1px solid #cbd5e1;overflow:hidden;'>"
                + "<div style='background:#0284c7;color:#ffffff;padding:18px 24px;'>"
                + "<h2 style='margin:0;font-size:20px;'>PetCare - Khôi phục mật khẩu</h2>"
                + "</div>"
                + "<div style='padding:24px;'>"
                + "<p style='margin-top:0;font-size:15px;'>Xin chào <b>" + safeName + "</b>,</p>"
                + "<p style='font-size:14px;line-height:1.5;'>Hệ thống PetCare đã cấp lại mật khẩu tạm cho tài khoản <b>@" + safeUser + "</b>:</p>"
                + "<div style='margin:20px 0;padding:16px;text-align:center;background:#e0f2fe;border-radius:10px;border:1px dashed #0284c7;'>"
                + "<span style='font-size:28px;font-weight:bold;letter-spacing:5px;color:#0369a1;'>" + safeTemp + "</span>"
                + "</div>"
                + "<p style='font-size:13.5px;color:#334155;line-height:1.5;'>Hãy dùng mật khẩu tạm này để đăng nhập vào ứng dụng, "
                + "sau đó vào <b>Tab Tài khoản &rarr; Đổi mật khẩu</b> để đặt lại mật khẩu riêng của bạn.</p>"
                + "<p style='font-size:13px;color:#64748b;line-height:1.5;'>Nếu bạn không yêu cầu đặt lại mật khẩu, hãy đăng nhập và đổi mật khẩu ngay để bảo vệ tài khoản.</p>"
                + "<hr style='border:none;border-top:1px solid #e2e8f0;margin:20px 0;'>"
                + "<p style='margin:0;font-size:12px;color:#64748b;'>Email tự động từ hệ thống PetCare - Vui lòng không trả lời email này.</p>"
                + "</div></div></body></html>";

        EXECUTOR.execute(() -> {
            try {
                sendViaSmtp(host, port, user, pass, recipientEmail.trim(), subject, htmlBody);
                MAIN_HANDLER.post(callback::onSuccess);
            } catch (Exception e) {
                Log.e(TAG, "SMTP send failed", e);
                String friendly = mapErrorMessage(e);
                MAIN_HANDLER.post(() -> callback.onError(friendly));
            }
        });
    }

    private static void sendViaSmtp(String host, int port, String user, String pass,
                                    String to, String subject, String htmlBody) throws IOException {
        Socket socket = null;
        try {
            if (port == 465) {
                // Implicit SSL/TLS (Gmail / Zoho / đa số SMTP cổng 465)
                Socket raw = new Socket();
                raw.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
                raw.setSoTimeout(TIMEOUT_MS);
                SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                SSLSocket ssl = (SSLSocket) factory.createSocket(raw, host, port, true);
                ssl.startHandshake();
                socket = ssl;
            } else {
                // Plain -> STARTTLS (Outlook / Office365 / Gmail cổng 587)
                Socket raw = new Socket();
                raw.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
                raw.setSoTimeout(TIMEOUT_MS);
                socket = raw;
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            expectCode(readResponse(reader), 220, "Máy chủ SMTP không sẵn sàng");
            sendCommand(writer, "EHLO petcare.local");
            expectCode(readResponse(reader), 250, "Lỗi bắt tay EHLO");

            if (port != 465) {
                sendCommand(writer, "STARTTLS");
                expectCode(readResponse(reader), 220, "Máy chủ không hỗ trợ STARTTLS");
                SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                SSLSocket ssl = (SSLSocket) factory.createSocket(socket, host, port, true);
                ssl.startHandshake();
                socket = ssl;
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                sendCommand(writer, "EHLO petcare.local");
                expectCode(readResponse(reader), 250, "Lỗi EHLO sau STARTTLS");
            }

            // AUTH LOGIN (tương thích Gmail App Password, Outlook SMTP, email doanh nghiệp)
            sendCommand(writer, "AUTH LOGIN");
            expectCode(readResponse(reader), 334, "Không khởi tạo được đăng nhập SMTP");
            sendCommand(writer, base64Single(user));
            expectCode(readResponse(reader), 334, "Email gửi không được chấp nhận");
            sendCommand(writer, base64Single(pass));
            SmtpReply authReply = readResponse(reader);
            if (authReply.code != 235) {
                throw new SmtpAuthException(authReply.code + " " + authReply.text);
            }

            sendCommand(writer, "MAIL FROM:<" + user + ">");
            expectCode(readResponse(reader), 250, "Địa chỉ gửi không hợp lệ");
            sendCommand(writer, "RCPT TO:<" + to + ">");
            expectCode(readResponse(reader), 250, "Địa chỉ nhận không hợp lệ");
            sendCommand(writer, "DATA");
            expectCode(readResponse(reader), 354, "Máy chủ không chấp nhận nội dung email");

            String dateHeader = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(new Date());
            String encodedSubject = "=?UTF-8?B?" + base64Single(subject) + "?=";
            String encodedFromName = "=?UTF-8?B?" + base64Single("PetCare Support") + "?=";
            String bodyBase64 = Base64.encodeToString(htmlBody.getBytes(StandardCharsets.UTF_8), Base64.CRLF);

            StringBuilder message = new StringBuilder();
            message.append("From: ").append(encodedFromName).append(" <").append(user).append(">\r\n");
            message.append("To: <").append(to).append(">\r\n");
            message.append("Date: ").append(dateHeader).append("\r\n");
            message.append("Subject: ").append(encodedSubject).append("\r\n");
            message.append("MIME-Version: 1.0\r\n");
            message.append("Content-Type: text/html; charset=UTF-8\r\n");
            message.append("Content-Transfer-Encoding: base64\r\n");
            message.append("\r\n");
            message.append(bodyBase64);
            if (!bodyBase64.endsWith("\r\n")) {
                message.append("\r\n");
            }
            message.append(".\r\n");

            writer.write(message.toString());
            writer.flush();
            expectCode(readResponse(reader), 250, "Gửi nội dung email thất bại");

            try {
                sendCommand(writer, "QUIT");
            } catch (Exception ignored) {
            }
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static void sendCommand(BufferedWriter writer, String cmd) throws IOException {
        writer.write(cmd);
        writer.write("\r\n");
        writer.flush();
    }

    private static SmtpReply readResponse(BufferedReader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        int code = -1;
        String line;
        while ((line = reader.readLine()) != null) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
            if (line.length() >= 3) {
                try {
                    code = Integer.parseInt(line.substring(0, 3));
                } catch (NumberFormatException ignored) {
                }
            }
            // Dòng cuối phản hồi SMTP có dấu cách tại vị trí thứ 4 (hoặc ngắn hơn 4 ký tự)
            if (line.length() < 4 || line.charAt(3) == ' ') {
                break;
            }
        }
        if (code == -1) {
            throw new IOException("Kết nối SMTP bị ngắt đột ngột");
        }
        return new SmtpReply(code, sb.toString());
    }

    private static void expectCode(SmtpReply reply, int expected, String errPrefix) throws IOException {
        if (reply.code != expected && !(expected == 250 && (reply.code == 251 || reply.code == 250))) {
            throw new IOException(errPrefix + " (" + reply.code + ")");
        }
    }

    private static String base64Single(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String mapErrorMessage(Exception e) {
        if (e instanceof SmtpAuthException) {
            return "Đăng nhập SMTP thất bại (sai email hoặc chưa dùng Mật khẩu ứng dụng 16 ký tự).";
        }
        if (e instanceof UnknownHostException) {
            return "Không kết nối được máy chủ email. Hãy kiểm tra Internet và SMTP_HOST.";
        }
        if (e instanceof SocketTimeoutException) {
            return "Máy chủ email phản hồi quá lâu. Vui lòng thử gửi lại.";
        }
        return "Không gửi được email OTP lúc này. Kiểm tra mạng hoặc cấu hình SMTP trong local.properties.";
    }

    private static class SmtpReply {
        final int code;
        final String text;
        SmtpReply(int code, String text) {
            this.code = code;
            this.text = text;
        }
    }

    private static class SmtpAuthException extends IOException {
        SmtpAuthException(String msg) {
            super(msg);
        }
    }
}
