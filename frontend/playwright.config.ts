import {defineConfig} from '@playwright/test';
export default defineConfig({testDir:'./tests',workers:1,retries:0,timeout:45000,reporter:[['list'],['html',{open:'never'}]],use:{baseURL:process.env.APP_URL||'http://127.0.0.1:5173',channel:'msedge',headless:true,viewport:{width:1440,height:1060},screenshot:'only-on-failure',trace:'retain-on-failure'}});
