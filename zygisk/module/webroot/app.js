import {parseTrace} from "./trace.js";
// XA module settings and crash diagnostics. Fixed command paths; user IDs validated.
const root='/data/adb/modules/xa_zygisk';
const packages={qq:'com.tencent.mobileqq',tim:'com.tencent.tim'};
const byId=id=>document.getElementById(id);
const switches=[...document.querySelectorAll('input[data-key]')];
let users=[], uid=0, busy=false, ready=false, flags={};
const tqModule="/data/adb/modules/zygisk_tcqt";
const tqData="/data/adb/tcqt";
async function tqState(key){
 if(!Object.hasOwn(packages,key)||!Number.isSafeInteger(uid)||uid<0||uid>21474)throw Error("无效作用域");
 const marker=(uid===0?tqData:`${tqData}/user_${uid}`)+`/${key}.disable`;
 const result=(await exec(`if [ ! -d ${tqModule} ]; then echo absent; elif [ -e ${tqModule}/disable ] || [ -e ${tqModule}/remove ]; then echo off; elif [ ! -f ${tqModule}/module.prop ]; then echo unknown; elif [ -e ${marker} ]; then echo off; else echo on; fi`)).trim();
 if(!["absent","off","on","unknown"].includes(result))return "unknown";return result;
}
function conflictNotice(){
 const active=["qq","tim"].filter(k=>flags[k+"Installed"]&&flags[k+"Tq"]==="on");
 const overlap=active.filter(k=>flags[k]);
 const unknown=["qq","tim"].filter(k=>flags[k+"Installed"]&&flags[k+"Tq"]==="unknown");
 const n=byId("tq-notice");n.hidden=!ready||(!active.length&&!unknown.length);
 n.textContent=overlap.length?`检测到当前用户 ${uid} 的 ${overlap.map(k=>k.toUpperCase()).join("、")} 同时启用 XA 和 TCQT。请关闭其中一方，再彻底结束对应应用或重启手机。`:active.length?`TCQT 已启用 ${active.map(k=>k.toUpperCase()).join("、")}：XA 不允许在此页重新开启重叠作用域。`:unknown.length?"TCQT 状态未能确认；请检查 TCQT 作用域。":"";
}
const message=s=>{byId('message').textContent=s;};
const error=s=>{byId('error').textContent=s;byId('error').hidden=!s;};
function exec(cmd, timeoutMs=30000){return new Promise((resolve,reject)=>{
 if(typeof window.ksu?.exec!=='function'){reject(new Error('请在 KernelSU WebUI 中打开'));return;}
 const cb='xa_cb_'+Math.random().toString(36).slice(2);
 const timer=setTimeout(()=>{delete window[cb];reject(new Error('管理器响应超时'));},timeoutMs);
 window[cb]=(errno,stdout,stderr)=>{clearTimeout(timer);delete window[cb];Number(errno)===0?resolve(String(stdout||'')):reject(new Error(String(stderr||'命令执行失败')));};
 try{window.ksu.exec(cmd,'{}',cb);}catch(e){clearTimeout(timer);delete window[cb];reject(e);}
});}
const globalFlag=key=>key==='debug'||key==='trace';
function path(key){if(globalFlag(key))return root+'/'+key+'.enable';if(!Object.hasOwn(packages,key)||!Number.isSafeInteger(uid)||uid<0||uid>21474)throw Error('无效作用域');return uid===0?`${root}/disable_${key}`:`${root}/user_${uid}_enable_${key}`;}
function render(){for(const input of switches){const key=input.dataset.key;input.checked=ready&&Boolean(flags[key]);input.disabled=busy||!ready||(!globalFlag(key)&&!flags[key+'Installed']);}
 byId('trace-refresh').disabled=busy||!ready;byId('trace-report').disabled=busy||!ready;byId('trace-state').textContent=!ready?'未读取':flags.trace?'追踪已开启':'追踪已关闭';byId('users').disabled=busy||!ready;byId('reload').disabled=busy;byId('share').disabled=busy||!ready;byId('share-label').textContent=busy?'处理中…':'导出脱敏日志';conflictNotice();}
async function refresh(){if(busy)return;busy=true;ready=false;error('');render();try{
 const list=await exec('pm list users');
 const parsed=[...list.matchAll(/UserInfo\{(\d+):([^:}]*)/g)].map(m=>({id:Number(m[1]),name:m[2].trim()||`用户 ${m[1]}`})).filter(u=>Number.isSafeInteger(u.id)&&u.id>=0&&u.id<=21474);
 if(!parsed.length)throw Error('无法读取系统用户');users=parsed.sort((a,b)=>a.id-b.id);if(!users.some(u=>u.id===uid))uid=users[0].id;
 byId('users').replaceChildren(...users.map(u=>{const el=document.createElement('option');el.value=String(u.id);el.textContent=`${u.name} · ${u.id}`;return el;}));byId('users').value=String(uid);byId('users-section').hidden=users.length<2;
 const installed=(await exec(`pm list packages --user ${uid}`)).trim().split(/\r?\n/);
 for(const key of Object.keys(packages)){flags[key+'Installed']=installed.includes('package:'+packages[key]);byId(key+'-status').textContent=flags[key+'Installed']?'已安装':'未安装';byId(key+'-status').classList.toggle('available',flags[key+'Installed']);}
 for(const key of ['qq','tim','debug','trace']){const present=(await exec(`if [ -f ${path(key)} ]; then echo 1; else echo 0; fi`)).trim()==='1';flags[key]=(globalFlag(key)||uid!==0)?present:!present;}
 for(const key of ['qq','tim'])flags[key+'Tq']=await tqState(key);
 ready=true;
 }catch(e){error(String(e.message||e));}finally{busy=false;render();}}
for(const input of switches)input.addEventListener('change',async()=>{if(busy||!ready)return;const key=input.dataset.key,enabled=input.checked;busy=true;render();error('');try{if(!globalFlag(key)&&enabled){flags[key+'Tq']=await tqState(key);if(['on','unknown'].includes(flags[key+'Tq']))throw Error('当前应用的 TCQT 作用域已开启或状态未知，请先关闭 TCQT 对应作用域并刷新。');}const create=(globalFlag(key)||uid!==0)?enabled:!enabled;await exec(`${create?'touch':'rm -f'} ${path(key)}`);flags[key]=enabled;message('已保存，重新启动对应应用后生效。');}catch(e){error(String(e.message||e));}finally{busy=false;render();}});
byId('users').addEventListener('change',()=>{if(busy)return;const v=Number(byId('users').value);if(users.some(u=>u.id===v)){uid=v;refresh();}});
byId('reload').addEventListener('click',refresh);
byId('share').addEventListener('click',async()=>{if(busy||!ready)return;busy=true;render();error('');try{const result=await exec(`sh ${root}/export-logs.sh`,150000);message(result.trim());}catch(e){error(String(e.message||e));}finally{busy=false;render();}});
byId('trace-report').addEventListener('click',()=>byId('share').click());
byId('trace-refresh').addEventListener('click',async()=>{
 if(busy||!ready)return;busy=true;render();error('');
 try{
  const raw=await exec(`set -e; raw=$(logcat -b main -d -v threadtime -t 3000 -s 'XALog:I'); filtered=$(printf '%s\\n' "$raw" | awk -f ${root}/redact-logs.awk); printf '%s\\n' "$filtered" | grep -F ' [XA trace: ' | tail -n 120`);
  const trace=parseTrace(raw);
  byId('trace-count').textContent=String(trace.count);byId('trace-fail').textContent=String(trace.fail);byId('trace-max').textContent=trace.max===null?'—':`${trace.max} ms`;
  byId('trace-log').textContent=trace.rows.length?trace.rows.map(r=>`${r.time} PID ${r.pid} #${r.id} ← ${r.parent} ${r.stage} ${r.phase==='start'?'开始':`${r.result} ${r.ms}ms`}`).join('\n'):'暂无匹配记录';
  byId('trace-hint').textContent='最近日志窗口（所有已启用用户/进程），最多120条；可能包含旧会话。';
 }catch(e){error(String(e.message||e));}finally{busy=false;render();}
});
refresh();
