import { request, type FullConfig } from "@playwright/test";

export default async function productionReady(config: FullConfig) {
  const client = await request.newContext({ baseURL: config.projects[0].use.baseURL });
  const deadline = Date.now() + 60000;
  try {
    while (Date.now() < deadline) {
      try {
        const response = await client.get("/api/games", { timeout: 2000 });
        if (response.status() === 200) return;
      } catch {
        // The container may still be starting or applying Flyway migrations.
      }
      await new Promise((resolve) => setTimeout(resolve, 500));
    }
    throw new Error("公開用コンテナのAPIが60秒以内に起動しませんでした。");
  } finally {
    await client.dispose();
  }
}
