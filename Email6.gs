// Gắn vào một Google Sheet riêng. Không công khai quyền xem bảng tính.
const HEADER=["Mã lượt","Cập nhật","Lớp","Máy","STT 1","STT 2","Chế độ","Tiến độ","Thực hành /5","Giao tiếp /1","Tổng /6","Phân loại","Người nhận","Chủ đề","Lời chúc","Tệp","Cần bổ sung","Nhận xét GV","Phiên bản"];
const TAB='K6_Bai8_Email';
// Dán URL /exec ở mục Quản lý các tùy chọn triển khai vào giữa hai dấu nháy.
const WEB_APP_URL='';
function onOpen(){
  SpreadsheetApp.getUi().createMenu('Thư điện tử 6')
    .addItem('Mở ca học và tạo liên kết','startClass')
    .addItem('Đóng ca học','stopClass').addToUi();
}
function startClass(){
  const book=SpreadsheetApp.getActiveSpreadsheet();
  const sh=book.getSheetByName(TAB)||book.insertSheet(TAB);
  if(!sh.getLastRow())sh.appendRow(HEADER);
  if(sh.getRange(1,1,1,HEADER.length).getValues()[0].join('|')!==HEADER.join('|'))throw Error('Sai cấu trúc trang tính');
  const url=WEB_APP_URL.trim() || ScriptApp.getService().getUrl();
  if(!url||!url.endsWith('/exec'))throw Error('Cần triển khai ứng dụng web trước.');
  const key=Utilities.getUuid();
  PropertiesService.getScriptProperties().setProperties({BOOK:book.getId(),KEY:key,END:String(Date.now()+3*3600000)});
  const link='https://ph0823.github.io/MinhHoaBG/Tin6MoPhongEmail.html#web='+encodeURIComponent(url)+'&ca='+key;
  SpreadsheetApp.getUi().showModalDialog(HtmlService.createHtmlOutput('<p>Liên kết nộp bài trong 3 giờ. Chỉ gửi cho lớp.</p><textarea style="width:98%;height:110px" onclick="this.select()">'+link.replace(/&/g,'&amp;')+'</textarea>'),'Ca học mới');
}
function stopClass(){PropertiesService.getScriptProperties().deleteProperty('KEY')}
function plain_(s){return /^[\s]*[=+@-]/.test(s)?"'"+s:s}
function grade_(p){
  if(!p||!/^\d{1,10}(-\d{1,10}){3}$/.test(p.id)||typeof p.id!=='string'||!Number.isSafeInteger(p.rev)||p.rev<1||
    !['Kiểm tra','Luyện tập'].includes(p.mode)||typeof p.lop!=='string'||!/^6[A-Z.]\d{1,2}$/.test(p.lop)||
    typeof p.may!=='string'||!/^\d{1,3}$/.test(p.may)||+p.may<1||!Array.isArray(p.stt)||!p.stt.length||p.stt.length>2||
    p.stt.some(x=>typeof x!=='string'||!/^\d{1,2}$/.test(x)||+x<1||+x>50)||+p.stt[0]===+p.stt[1]||
    !Array.isArray(p.done)||p.done.length!==6||p.done.some(x=>typeof x!=='boolean')||typeof p.login!=='boolean'||
    !Array.isArray(p.answers)||p.answers.length!==5||p.answers.some(x=>!['','spam','safe'].includes(x))||
    typeof p.subject!=='string'||p.subject.length>150||typeof p.body!=='string'||p.body.length>2500||
    typeof p.to!=='string'||typeof p.file!=='string')throw Error('Dữ liệu không hợp lệ');
  const d=p.done.slice(),expected=['safe','spam','safe','spam','safe'];
  const correct=p.answers.filter((v,i)=>v===expected[i]),count=p.answers.filter(Boolean).length;
  d[4]=count>=3&&correct.length===count&&new Set(correct).size===2;
  d[1]=d[1]&&p.login;
  d[2]=d[2]&&/^(namtb6a|halt6a)@(?:phtin\.hht|thumophong\.example)$/i.test(p.to)&&p.file==='ThiepChucMung.png'&&!!p.subject.trim()&&!!p.body.trim();
  d[3]=d[3]&&d[2];
  const score=+d[0]+.5*p.login+.5*d[1]+2*d[2]+.5*d[3]+.5*d[5];
  return {score,steps:d.filter(Boolean).length,classification:correct.length+'/'+count,missing:d.map((v,i)=>v?'':'NV'+(i+1)).filter(Boolean).join(', '),product:d[2]};
}
function save_(sh,p){
  const g=grade_(p),n=sh.getLastRow();
  const found=n>1?sh.getRange(2,1,n-1,1).createTextFinder(p.id).matchEntireCell(true).findNext():null;
  const row=found?found.getRow():n+1;
  if(found&&Number(sh.getRange(row,19).getValue())>=p.rev)return;
  if(row>sh.getMaxRows())sh.insertRowsAfter(sh.getMaxRows(),100);
  // Chuẩn hóa khi nhận từ bản HS cũ hoặc bản chuyển tiếp.
  const recipient=g.product?p.to.replace(/@thumophong\.example$/i,'@phtin.hht'):'';
  const first=[p.id,new Date(),p.lop,+p.may,+p.stt[0],+p.stt[1]||'',p.mode,g.steps+' / 6',g.score];
  const last=[g.classification+' đúng',...(g.product?[recipient,plain_(p.subject),plain_(p.body),p.file]:['','','','']),g.missing];
  sh.getRange(row,1,1,9).setValues([first]);
  sh.getRange(row,11).setFormula('=IF(ISNUMBER(J'+row+');I'+row+'+J'+row+';"")');
  sh.getRange(row,12,1,6).setValues([last]);
  sh.getRange(row,2).setNumberFormat('dd/MM/yy HH:mm');
  sh.getRange(row,19).setValue(p.rev);
  SpreadsheetApp.flush();
}
function doPost(e){
  const reply=o=>ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
  const lock=LockService.getScriptLock();
  try{
    if(!e.postData||e.postData.contents.length>16000)return reply({ok:false});
    const data=JSON.parse(e.postData.contents),conf=PropertiesService.getScriptProperties().getProperties();
    if(!conf.KEY||conf.KEY!==data.key||!(Number(conf.END)>Date.now()))return reply({ok:false,closed:true});
    if(!lock.tryLock(12000))return reply({ok:false});
    const sheet=SpreadsheetApp.openById(conf.BOOK).getSheetByName(TAB);
    save_(sheet,data.work);
    return reply({ok:true,id:data.work.id,rev:data.work.rev});
  }catch(err){return reply({ok:false})}finally{if(lock.hasLock())lock.releaseLock()}
}
