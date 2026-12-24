'use strict';
const http=require('node:http');
const {photoRoute}=require('../opening-image');
const {createQuota}=require('./quota');

function server(env=process.env,send=fetch,quota=createQuota(env)){
  if(!env.GEMINI_API_KEY)throw Error('未設定圖片服務');
  const photo=photoRoute(env,send,quota);
  return http.createServer({requestTimeout:15000,headersTimeout:10000},(req,res)=>{
    res.setHeader('Cache-Control','no-store');
    if(req.method==='GET'&&req.url==='/healthz')return res.writeHead(200).end('ok');
    if(req.url!=='/opening-image')return res.writeHead(404).end();
    if(!['HEAD','POST'].includes(req.method))return res.writeHead(405).end();
    photo(req,res).catch(()=>{if(!res.headersSent)res.writeHead(503);res.end();});
  });
}
if(require.main===module)server().listen(Number(process.env.PORT||8080),'0.0.0.0');
module.exports={server};
