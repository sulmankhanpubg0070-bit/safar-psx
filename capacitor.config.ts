import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "pk.safarpsx.app",
  appName: "Safar PSX",
  webDir: "public",
  server: process.env.APP_URL
    ? {
        url: `${process.env.APP_URL.replace(/\/$/, "")}/app.html`,
        cleartext: process.env.APP_URL.startsWith("http://")
      }
    : undefined
};

export default config;
