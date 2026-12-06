// Only accept fixed-format XA-owned diagnostic spans. Reject raw or unknown content.
const event=/^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}) +([0-9]+) +[0-9]+ [VDIWEF] XALog *: \[XA trace: id=([0-9]{1,3}) parent=([0-9]{1,3}) stage=(task_function|task_http|prepare|function_call|http_call|callback) phase=(start|end result=(returned|failed|exception) ms=([0-9]{1,9}))\]$/;
export function parseTrace(text){
 const rows=[];
 for(const line of String(text).split(/\r?\n/).slice(-120)){
  const m=event.exec(line);if(!m)continue;
  rows.push({time:m[1],pid:m[2],id:m[3],parent:m[4],stage:m[5],phase:m[6]==='start'?'start':'end',result:m[7]||'',ms:m[8]===undefined?null:Number(m[8])});
 }
 const ends=rows.filter(r=>r.phase==='end');
 return {rows,count:ends.length,fail:ends.filter(r=>r.result!=='returned').length,max:ends.length?Math.max(...ends.map(r=>r.ms)):null};
}
