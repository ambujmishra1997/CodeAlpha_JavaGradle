package lab;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

public class Uptime {
    record Budget(BigDecimal allowed, BigDecimal balance) {}

    static Budget calculate(int days, BigDecimal target, BigDecimal used) {
        if (days < 1 || days > 366 || target.signum() < 0 ||
            target.compareTo(BigDecimal.valueOf(100)) > 0 || used.signum() < 0 ||
            used.compareTo(BigDecimal.valueOf(days * 1440L)) > 0) {
            throw new IllegalArgumentException();
        }
        BigDecimal total = BigDecimal.valueOf(days * 1440L);
        BigDecimal allowed = total.multiply(BigDecimal.ONE.subtract(target.movePointLeft(2)));
        return new Budget(allowed, allowed.subtract(used));
    }

    static BigDecimal decimal(String input) {
        if (!input.matches("[0-9]{1,6}([.][0-9]{1,4})?")) throw new IllegalArgumentException();
        return new BigDecimal(input);
    }

    static String number(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }

    static void send(HttpExchange request, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        request.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        request.sendResponseHeaders(status, bytes.length);
        try (var output = request.getResponseBody()) { output.write(bytes); }
    }

    static void handle(HttpExchange request) throws IOException {
        String path = request.getRequestURI().getPath();
        if (!request.getRequestMethod().equals("GET")) {
            request.getResponseHeaders().set("Allow", "GET");
            send(request, 405, "text/plain", "Use GET");
            return;
        }
        if (path.equals("/health")) { send(request, 200, "text/plain", "UP"); return; }
        if (!path.equals("/")) { send(request, 404, "text/plain", "Page not found"); return; }
        try {
            var params = new HashMap<String,String>();
            String query = request.getRequestURI().getRawQuery();
            if (query != null) {
                for (String pair : query.split("&")) {
                    String[] parts = pair.split("=", 2);
                    if (parts.length != 2) throw new IllegalArgumentException();
                    params.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                }
            }
            int days = Integer.parseInt(params.getOrDefault("days", "30"));
            var target = decimal(params.getOrDefault("target", "99.9"));
            var used = decimal(params.getOrDefault("used", "12"));
            Budget result = calculate(days, target, used);
            String label = result.balance().signum() < 0 ? "Over budget" : "Remaining";
            String html = PAGE.replace("@days", Integer.toString(days))
                    .replace("@target", number(target)).replace("@used", number(used))
                    .replace("@label", label).replace("@allowed", number(result.allowed()))
                    .replace("@balance", number(result.balance().abs()))
                    .replace("@color", result.balance().signum() < 0 ? "#ffb797" : "#70e7c6");
            send(request, 200, "text/html", html);
        } catch (IllegalArgumentException e) {
            send(request, 400, "text/html", "<p>Enter 1–366 whole days, a target from 0 to 100 and downtime within the period. Use up to four decimal places.</p><a href='/'>Reset calculator</a>");
        }
    }

    public static void main(String[] args) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(8081), 0);
        server.createContext("/", Uptime::handle);
        server.start();
        System.out.println("Uptime budget calculator listening on port 8081");
    }

    static final String PAGE = """
        <!doctype html><html lang="en"><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Uptime budget calculator</title>
        <style>
        *{box-sizing:border-box}body{margin:auto;padding:7vh 5%;max-width:900px;background:#101c30;color:#eef5ff;font:17px/1.5 system-ui}
        small{color:#70e7c6;letter-spacing:2px}h1{font-size:clamp(32px,6vw,52px);line-height:1.1}
        p,footer{color:#b6c6de}form{display:grid;gap:16px;grid-template-columns:repeat(auto-fit,minmax(185px,1fr));margin:32px 0}
        input,button{display:block;width:100%;font:inherit;border:1px solid #526580;border-radius:8px;padding:12px;background:#1b2e49;color:white;margin-top:8px}
        button{grid-column:1/-1;background:#70e7c6;color:#102034;cursor:pointer;font-weight:bold}
        section{border-left:4px solid @color;padding:18px 24px;background:#1b2e49}
        strong{display:block;font-size:clamp(24px,5vw,40px);color:@color;overflow-wrap:anywhere}
        footer{margin-top:32px;font-size:14px}
        </style><main><small>SERVICE RELIABILITY</small><h1>Uptime budget calculator</h1>
        <p>How much downtime can your service afford? Count every minute in the selected period.</p>
        <form method="get">
        <label>Period (days)<input type="number" min="1" max="366" name="days" value="@days" required></label>
        <label>Uptime target (%)<input type="number" min="0" max="100" step="0.0001" name="target" value="@target" required></label>
        <label>Downtime (min)<input type="number" min="0" step="0.0001" name="used" value="@used" required></label>
        <button>Calculate budget</button></form>
        <section>@label<strong>@balance min</strong>Allowed @allowed min · Used @used min</section>
        <footer>Ambuj Mishra · CodeAlpha DevOps · Java 21 and Gradle</footer></main></html>
        """;
}
