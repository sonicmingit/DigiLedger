import { defineConfig, type Plugin } from "vite";
import uni from "@dcloudio/vite-plugin-uni";
import http from "node:http";
import https from "node:https";

/**
 * Dev-only same-origin proxy for H5 testing against remote HTTP/HTTPS DigiLedger servers.
 * Avoids browser cross-site cookie blocking on localhost:5173 while keeping production H5
 * and Capacitor Android builds completely untouched.
 */
function devRemoteProxyPlugin(): Plugin {
  const prefix = "/__dl_dev_proxy__/";
  return {
    name: "digiledger-dev-remote-proxy",
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const rawUrl = req.url || "";
        if (!rawUrl.startsWith(prefix)) return next();

        const rest = rawUrl.slice(prefix.length);
        const slash = rest.indexOf("/");
        if (slash <= 0) {
          res.statusCode = 400;
          res.end("Missing target origin");
          return;
        }
        let targetOrigin: string;
        try {
          targetOrigin = decodeURIComponent(rest.slice(0, slash));
          const parsedOrigin = new URL(targetOrigin);
          if (!/^https?:$/i.test(parsedOrigin.protocol)) {
            res.statusCode = 400;
            res.end("Unsupported protocol");
            return;
          }
        } catch {
          res.statusCode = 400;
          res.end("Invalid target origin");
          return;
        }

        const targetPath = rest.slice(slash);
        const targetUrl = new URL(targetPath, targetOrigin);
        const transport = targetUrl.protocol === "https:" ? https : http;
        const headers: Record<string, string | string[] | undefined> = {
          ...req.headers,
          host: targetUrl.host,
          origin: targetUrl.origin,
          referer: `${targetUrl.origin}/`,
        };
        delete headers["accept-encoding"];

        const proxyReq = transport.request(
          targetUrl,
          {
            method: req.method,
            headers,
            rejectUnauthorized: false,
          },
          (proxyRes) => {
            const outHeaders: Record<string, string | string[] | undefined> = {
              ...proxyRes.headers,
            };
            const setCookie = outHeaders["set-cookie"];
            if (setCookie) {
              const list = Array.isArray(setCookie) ? setCookie : [setCookie];
              outHeaders["set-cookie"] = list.map((cookie) =>
                cookie
                  .replace(/;\s*Domain=[^;]*/gi, "")
                  .replace(/;\s*Secure\b/gi, "")
                  .replace(/;\s*SameSite=None/gi, "; SameSite=Lax"),
              );
            }
            res.writeHead(proxyRes.statusCode || 502, outHeaders);
            proxyRes.pipe(res);
          },
        );

        proxyReq.on("error", (err) => {
          if (!res.headersSent) {
            res.writeHead(502, { "Content-Type": "application/json; charset=utf-8" });
            res.end(JSON.stringify({ code: 502, msg: `开发代理连接失败: ${err.message}` }));
          }
        });

        req.pipe(proxyReq);
      });
    },
  };
}

export default defineConfig({
  plugins: [devRemoteProxyPlugin(), uni()],
  server: {
    proxy: {
      "/api": { target: "http://127.0.0.1:18080", changeOrigin: true },
      "/oss": { target: "http://127.0.0.1:18080", changeOrigin: true },
    },
  },
});
