import {test,expect} from '@playwright/test';
import {mkdirSync} from 'node:fs';
import {resolve} from 'node:path';
const output=resolve('../docs/screenshots');mkdirSync(output,{recursive:true});
async function login(page:any,username='student',password='LabDemo#2026'){
 if(!await page.getByRole('heading',{name:'欢迎来到知行 Lab'}).isVisible())await page.goto('/');await page.getByLabel('账号',{exact:true}).fill(username);await page.getByLabel('密码',{exact:true}).fill(password);await page.getByRole('button',{name:'登录平台',exact:true}).click();await expect(page.getByRole('heading',{name:/好，/})).toBeVisible();
}
test('student and admin complete an actual reservation approval and cancellation',async({page})=>{
 const errors:string[]=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto('/');await expect(page.getByRole('heading',{name:'欢迎来到知行 Lab'})).toBeVisible();await page.screenshot({path:resolve(output,'01-login.png'),fullPage:true});
 await login(page);await expect(page.getByText('当前可用实验室')).toBeVisible();await page.screenshot({path:resolve(output,'02-dashboard.png'),fullPage:true});
 await page.getByRole('button',{name:'实验室预约',exact:true}).click();await expect(page.locator('.resource-card')).toHaveCount(6);await page.screenshot({path:resolve(output,'03-laboratories.png'),fullPage:true});
 await page.getByRole('button',{name:'选择时段',exact:true}).first().click();const modal=page.getByRole('dialog');
 const future=new Date();future.setDate(future.getDate()+20);const day=`${future.getFullYear()}-${String(future.getMonth()+1).padStart(2,'0')}-${String(future.getDate()).padStart(2,'0')}`;
 await modal.locator('input[type=date]').fill(day);await modal.getByLabel('开始时间').selectOption('10:00');await modal.getByLabel('结束时间').selectOption('11:00');
 const purpose='浏览器验收 '+Date.now();await modal.getByLabel('使用目的').fill(purpose);await modal.getByRole('button',{name:'提交预约',exact:true}).click();await expect(modal).not.toBeVisible();
 await page.getByRole('button',{name:'我的预约',exact:true}).click();await expect(page.getByText(purpose,{exact:true})).toBeVisible();await page.screenshot({path:resolve(output,'04-my-reservations.png'),fullPage:true});
 await page.getByRole('button',{name:'退出登录',exact:true}).click();await expect(page.getByRole('heading',{name:'欢迎来到知行 Lab'})).toBeVisible();await login(page,'admin','LabAdmin#2026');await page.getByRole('button',{name:'预约审批',exact:true}).click();
 const row=page.getByRole('row').filter({hasText:purpose});await expect(row).toBeVisible();await page.screenshot({path:resolve(output,'05-admin-approvals.png'),fullPage:true});await row.getByRole('button',{name:'批准',exact:true}).click();await page.getByRole('dialog').getByRole('button',{name:'批准预约',exact:true}).click();await expect(page.getByRole('dialog')).not.toBeVisible();
 await page.getByRole('button',{name:'退出登录',exact:true}).click();await expect(page.getByRole('heading',{name:'欢迎来到知行 Lab'})).toBeVisible();await login(page);await page.getByRole('button',{name:'我的预约',exact:true}).click();const own=page.getByRole('row').filter({hasText:purpose});await expect(own.getByText('已批准')).toBeVisible();await own.getByRole('button',{name:'取消预约',exact:true}).click();await page.getByRole('dialog').getByRole('button',{name:'取消预约',exact:true}).click();await expect(page.getByRole('dialog')).not.toBeVisible();await expect(own.getByText('已取消')).toBeVisible();
 await page.getByRole('button',{name:'教学与架构',exact:true}).click();await expect(page.getByText('数据库已连接',{exact:true})).toBeVisible();await page.screenshot({path:resolve(output,'06-teaching.png'),fullPage:true});
 expect(errors).toEqual([]);
});
test('mobile navigation, equipment catalog and dialog have no horizontal overflow',async({page})=>{
 await page.setViewportSize({width:390,height:844});await login(page);await page.screenshot({path:resolve(output,'07-mobile-dashboard.png'),fullPage:true});
 expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
 await page.getByRole('button',{name:'打开导航'}).click();await page.getByRole('button',{name:'设备借用',exact:true}).click();await expect(page.locator('.resource-card').first()).toBeVisible();expect(await page.locator('.resource-card').count()).toBeGreaterThanOrEqual(6);await page.screenshot({path:resolve(output,'08-mobile-equipment.png'),fullPage:true});
 await page.getByRole('button',{name:'预约借用',exact:true}).first().click();await expect(page.getByRole('dialog')).toBeVisible();await page.screenshot({path:resolve(output,'09-mobile-booking.png'),fullPage:true});
 await page.getByRole('button',{name:'关闭弹窗'}).click();expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
});
test('admin manages resources, global search selects equipment, and audit records the changes',async({page})=>{
 await login(page,'admin','LabAdmin#2026');await page.getByRole('button',{name:'资源管理',exact:true}).click();await expect(page.getByRole('columnheader',{name:'资源名称',exact:true})).toBeVisible();
 const row=page.getByRole('row').filter({hasText:'EQ-UI-VERIFY'});
 if(await row.count())await row.getByRole('button',{name:'编辑资源'}).click();else await page.getByRole('button',{name:'添加资源'}).click();
 const modal=page.getByRole('dialog');await modal.getByLabel('资源编号').fill('EQ-UI-VERIFY');
 if(await modal.getByLabel('资源类型').isEnabled())await modal.getByLabel('资源类型').selectOption('EQUIPMENT');
 await modal.getByLabel('资源名称').fill('浏览器验收设备');await modal.getByLabel('分类',{exact:true}).fill('验收设备');await modal.getByLabel('所在位置').fill('教学验收工位');await modal.getByLabel('开放状态').selectOption('ACTIVE');await modal.getByLabel('资源介绍').fill('可重复执行的界面验收资源，验收结束后置为维护状态。');await modal.getByLabel('设施标签').fill('教学验收,独立设备');await modal.getByRole('button',{name:'保存资源'}).click();await expect(modal).not.toBeVisible();
 await expect(row).toBeVisible();await page.screenshot({path:resolve(output,'10-resource-management.png'),fullPage:true});
 await page.getByRole('textbox',{name:'搜索资源',exact:true}).fill('浏览器验收设备');await page.getByRole('textbox',{name:'搜索资源',exact:true}).press('Enter');await expect(page.getByRole('heading',{name:'好工具，让探索更进一步'})).toBeVisible();await expect(page.locator('.resource-card')).toHaveCount(1);
 await page.getByRole('button',{name:'资源管理',exact:true}).click();await row.getByRole('button',{name:'编辑资源'}).click();await page.getByRole('dialog').getByLabel('开放状态').selectOption('MAINTENANCE');await page.getByRole('dialog').getByRole('button',{name:'保存资源'}).click();await expect(page.getByRole('dialog')).not.toBeVisible();await expect(row.getByText('维护中')).toBeVisible();
 await page.getByRole('button',{name:'操作记录',exact:true}).click();await expect(page.getByText('保存资源 浏览器验收设备',{exact:true}).first()).toBeVisible();await page.screenshot({path:resolve(output,'11-audit-log.png'),fullPage:true});
});
