import { test,expect,type Page } from "@playwright/test";
async function registerAndLogin(page:Page,id:string) {
  await page.goto("/register");await page.getByLabel("ログインID").fill(id);
  await page.getByLabel("パスワード").fill("recruitment-e2e-passphrase");await page.getByLabel("表示名").fill("募集テスト利用者");
  await page.getByRole("button",{name:"登録する"}).click();await expect(page.getByText("登録完了")).toBeVisible();
  await page.getByRole("link",{name:"ログインへ進む"}).click();await page.getByLabel("ログインID").fill(id);
  await page.getByLabel("パスワード").fill("recruitment-e2e-passphrase");await page.getByRole("button",{name:"ログインする"}).click();
  await expect(page.getByText("募集テスト利用者でログイン中")).toBeVisible();
}
test("create, search, join, private meeting, cancel, manage and personal history",async({page,browser})=>{
  const suffix=Date.now().toString();await registerAndLogin(page,"ro_"+suffix);
  await page.goto("/recruitments/new");await page.getByLabel("タイトル").fill("一緒に遊ぼう "+suffix);
  const description="募集文の一行目\n二行目 😀";await page.getByLabel("募集文").fill(description);
  const tomorrow=new Date(Date.now()+86400000).toISOString().slice(0,16);
  await page.getByLabel("開始予定日時（日本時間）").fill(tomorrow);
  await page.getByLabel("合流情報（任意・参加者向け）").fill("秘密の合流先\n部屋番号123");
  await page.getByRole("button",{name:"募集を公開する"}).click();
  await page.getByRole("link",{name:"作成した募集を見る"}).click();
  const detailPath=new URL(page.url()).pathname;
  await expect(page.getByText(description,{exact:true})).toBeVisible();
  const context=await browser.newContext();const player=await context.newPage();
  try {
    await player.goto("/");await player.getByRole("combobox").selectOption("VALORANT");
    await player.getByRole("link",{name:"一緒に遊ぼう "+suffix}).click();
    await expect(player.getByText("秘密の合流先",{exact:false})).toHaveCount(0);
    await registerAndLogin(player,"rp_"+suffix);await player.goto(detailPath);
    await player.getByRole("button",{name:"参加する",exact:true}).click();
    await expect(player.getByText("参加が確定しました。")).toBeVisible();
    await expect(player.getByText("秘密の合流先 部屋番号123",{exact:true})).toBeVisible();
    await player.goto("/mypage");await player.getByRole("tab",{name:"参加中",exact:true}).click();await expect(player.getByRole("tabpanel",{name:"参加中"}).getByRole("link",{name:"一緒に遊ぼう "+suffix})).toBeVisible();
    await player.goto(detailPath);await player.getByRole("button",{name:"参加をキャンセルする"}).click();
    await expect(player.getByText("参加をキャンセルしました。")).toBeVisible();await expect(player.getByRole("heading",{name:"合流情報",exact:true})).toHaveCount(0);
    await player.goto("/mypage");await player.getByRole("tab",{name:"参加中",exact:true}).click();await expect(player.getByRole("tabpanel",{name:"参加中"}).getByText("該当する募集はありません。")).toBeVisible();
    await page.getByLabel("合流情報を編集").fill("更新した合流先");await page.getByRole("button",{name:"合流情報を保存"}).click();await expect(page.getByText("更新した合流先",{exact:true})).toBeVisible();
    await page.getByRole("button",{name:"募集を締め切る"}).click();await page.getByRole("button",{name:"実行する"}).click();await expect(page.getByText("手動締め切り",{exact:true})).toBeVisible();
    await page.getByRole("button",{name:"募集を再開する"}).click();await page.getByRole("button",{name:"実行する"}).click();await expect(page.getByText("受付中",{exact:true})).toBeVisible();
    await player.goto(detailPath);await player.getByRole("button",{name:"参加する",exact:true}).click();await expect(player.getByText("更新した合流先",{exact:true})).toBeVisible();
    await page.getByRole("button",{name:"開催を中止する"}).click();await page.getByRole("button",{name:"実行する"}).click();await expect(page.getByText("中止",{exact:true})).toBeVisible();
    await player.reload();await expect(player.getByText("中止",{exact:true})).toBeVisible();await expect(player.getByRole("heading",{name:"合流情報",exact:true})).toHaveCount(0);
    await page.goto("/mypage");await expect(page.getByRole("tabpanel",{name:"募集中"}).getByText("中止",{exact:false})).toBeVisible();
  } finally {await context.close().catch(()=>undefined);}
});
