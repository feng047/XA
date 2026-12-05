/* KernelSU WebUI JS bridge. Only fixed module-local commands are allowed. */
const root='/data/adb/modules/xa_zygisk';
const flags={qq:root+'/disable_qq',tim:root+'/disable_tim'};
const status=document.getElementById('status');
function exec(cmd){return new Promise((resolve,reject)=>{
  if(!window.ksu || typeof window.ksu.exec!=='function') {reject(new Error('需要 KernelSU WebUI 环境'));return;}
  const cb='xa_cb_'+Math.random().toString(36).slice(2);
  const timer=setTimeout(()=>{delete window[cb];reject(new Error('管理器响应超时'));},30000);
  window[cb]=(errno,stdout,stderr)=>{clearTimeout(timer);delete window[cb]; if(Number(errno)!==0)reject(new Error(String(stderr||'命令执行失败')));else resolve(String(stdout||''));};
  try{window.ksu.exec(cmd,'{}',cb);}catch(e){clearTimeout(timer);delete window[cb];reject(e);}
});}
async function refresh(){
  try{for(const id of Object.keys(flags)){const box=document.getElementById(id);box.disabled=true;box.checked=(await exec(`if [ -e ${flags[id]} ]; then echo off; else echo on; fi`)).trim()==='on';box.disabled=false;}
  status.textContent='配置读取成功（不是实际注入状态）。';}catch(e){status.textContent=String(e);for(const id of Object.keys(flags))document.getElementById(id).disabled=true;}
}
for(const id of Object.keys(flags)){const box=document.getElementById(id);box.addEventListener('change',async()=>{box.disabled=true;try{await exec(box.checked?`rm -f ${flags[id]}`:`touch ${flags[id]}`);await refresh();status.textContent='范围已保存，彻底退出并重新打开对应 App 后生效。';}catch(e){status.textContent=String(e);box.checked=!box.checked;box.disabled=false;}});}
document.getElementById('reload').addEventListener('click',refresh);refresh();
