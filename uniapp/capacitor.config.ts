import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "com.sonic.digiledger",
  appName: "数字账本",
  webDir: "dist/build/h5",
  bundledWebRuntime: false,
  android: {
    allowMixedContent: true,
  },
  plugins: {
    CapacitorHttp: {
      enabled: true,
    },
  },
};

export default config;
