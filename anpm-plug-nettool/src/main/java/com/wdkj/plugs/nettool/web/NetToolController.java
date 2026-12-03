package com.wdkj.plugs.nettool.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.nettool.service.IToolOperationServer;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;


/**
 * @ClassName ArriveVerifyController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:10
 */
@Controller
@RequestMapping("/nettool")

public class NetToolController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(NetToolController.class);

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private IToolOperationServer toolOperationServer;


    @PostMapping("/sendDialParam")

    @ResponseBody
    public Result<?> dialTest(String topic, String queryParam) {
        try {
            if (StringUtils.isAllBlank(topic, queryParam)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR);
            }
            log.info(localeMessage.getMessage("nettool.TKT") + topic + localeMessage.getMessage("nettool.parameter") + queryParam + "--------------");
            kafkaTemplate.send(topic, queryParam);
            return new Result<>(MessageEnum.SUCCESS_ACTION);
        } catch (Exception e) {
            log.error("nettool-sendDialParam Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    @GetMapping("/tool/index.html")
    public void toolIndex(HttpServletResponse response) {
        try {
            response.setContentType("text/html;charset=utf-8");
            response.getWriter().write(getHtmlContent());
            // 可选：response.getWriter().flush(); 容器通常会自动刷新
        } catch (Exception e) {
            log.warn("页面加失败", e);
            // 建议给客户端返回一个简单错误提示
            try {
                response.setContentType("text/html;charset=utf-8");
                response.getWriter().write("<h3>页面加载失败，请稍后重试</h3>");
            } catch (IOException ex) {
                log.warn("输出错误信息失败", ex);
            }
        }
    }


    private String getHtmlContent() {
        return "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>在线SQL查询工具</title><style>*{margin:0;padding:0;box-sizing:border-box}body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Oxygen,Ubuntu,Cantarell,sans-serif;background:linear-gradient(135deg,#667eea 0,#764ba2 100%);min-height:100vh;color:#2d3748;line-height:1.6}.container{max-width:1400px;margin:0 auto;padding:20px}.table-line{width:98%;margin:0 auto;border:1px solid rgba(226,232,240,.8);border-radius:12px;font-size:14px;background:rgba(255,255,255,.9);transition:all .3s ease}.table-line td,.table-line th{color:#2d3748;padding:10px 10px;text-align:left;border:1px solid rgba(255,255,255,.2)}@media (max-width:768px){.container{padding:15px}.header h1{font-size:2em}.header p{font-size:1em}.search-controls{flex-direction:column;gap:15px}.realtime-controls{width:100%;justify-content:center}.btn{padding:12px 20px;font-size:14px}.file-list{grid-template-columns:1fr}}@media (max-width:480px){.header h1{font-size:2em}.result-panel,.search-panel{padding:10px}.log-line{padding:10px 15px;font-size:12px}}.header{background:rgba(255,255,255,.95);backdrop-filter:blur(10px);color:#2d3748;padding:10px 10px;border-radius:20px;margin-bottom:30px;text-align:center;box-shadow:0 20px 40px rgba(0,0,0,.1);border:1px solid rgba(255,255,255,.2)}.header h1{font-size:2em;margin-bottom:15px;font-weight:800;background:linear-gradient(135deg,#667eea 0,#764ba2 100%);-webkit-background-clip:text;-webkit-text-fill-color:transparent;background-clip:text;text-shadow:0 4px 8px rgba(0,0,0,.1)}.header p{font-size:1em;opacity:.8;color:#4a5568;font-weight:500}.search-panel{background:rgba(255,255,255,.95);backdrop-filter:blur(10px);padding:10px;border-radius:20px;box-shadow:0 20px 40px rgba(0,0,0,.1);margin-bottom:30px;border:1px solid rgba(255,255,255,.2)}.form-row{display:flex;gap:15px;margin-bottom:15px;flex-wrap:wrap}.form-group{flex:1;min-width:200px}.form-group label{display:block;margin-bottom:8px;font-weight:600;color:#2d3748;font-size:15px}.form-group input,.form-group select,.form-group textarea{width:100%;padding:12px 16px;border:2px solid rgba(226,232,240,.8);border-radius:12px;font-size:14px;background:rgba(255,255,255,.9);transition:all .3s ease}.form-group input:focus,.form-group select:focus,.form-group textarea:focus{outline:0;border-color:#667eea;box-shadow:0 0 0 4px rgba(102,126,234,.1);background:#fff;transform:translateY(-2px)}.btn{padding:12px 24px;border:none;border-radius:12px;cursor:pointer;font-size:14px;font-weight:600;transition:all .3s cubic-bezier(.4,0,.2,1);position:relative;overflow:hidden}.btn::before{content:'';position:absolute;top:0;left:-100%;width:100%;height:100%;background:linear-gradient(90deg,transparent,rgba(255,255,255,.2),transparent);transition:left .5s}.btn:hover::before{left:100%}.btn-primary{background:linear-gradient(135deg,#667eea 0,#764ba2 100%);color:#fff;box-shadow:0 8px 25px rgba(102,126,234,.3)}.btn-primary:hover{transform:translateY(-3px);box-shadow:0 15px 35px rgba(102,126,234,.4)}.btn-success{background:linear-gradient(135deg,#48bb78 0,#38a169 100%);color:#fff;box-shadow:0 8px 25px rgba(72,187,120,.3)}.btn-success:hover{transform:translateY(-3px);box-shadow:0 15px 35px rgba(72,187,120,.4)}.result-panel{background:rgba(255,255,255,.95);backdrop-filter:blur(10px);border-radius:20px;box-shadow:0 20px 40px rgba(0,0,0,.1);border:1px solid rgba(255,255,255,.2);overflow:hidden}.result-header{background:linear-gradient(135deg,#f7fafc 0,#edf2f7 100%);padding:20px 30px;border-bottom:1px solid rgba(226,232,240,.5);display:flex;justify-content:space-between;align-items:center;font-weight:600}.log-content{max-height:700px;overflow-y:auto;font-family:'JetBrains Mono','Fira Code','Courier New',monospace;font-size:13px;line-height:1.5;background:linear-gradient(135deg,#f7fafc 0,#edf2f7 100%)}.log-line{padding:12px 20px;border-bottom:1px solid rgba(226,232,240,.3);white-space:pre-wrap;word-break:break-all;transition:all .2s ease;border-radius:8px;margin:2px 0}.log-line:hover{background:rgba(102,126,234,.05);transform:translateX(5px);box-shadow:0 2px 8px rgba(0,0,0,.1)}.log-line.error{background:linear-gradient(90deg,rgba(245,101,101,.1) 0,rgba(255,255,255,.05) 100%);border-left:4px solid #f56565;border-radius:0 8px 8px 0}.log-line.warn{background:linear-gradient(90deg,rgba(237,137,54,.1) 0,rgba(255,255,255,.05) 100%);border-left:4px solid #ed8936;border-radius:0 8px 8px 0}.log-line.info{background:linear-gradient(90deg,rgba(102,126,234,.1) 0,rgba(255,255,255,.05) 100%);border-left:4px solid #667eea;border-radius:0 8px 8px 0}.pagination{padding:20px 30px;display:flex;justify-content:space-between;align-items:center;background:linear-gradient(135deg,#f7fafc 0,#edf2f7 100%);border-top:1px solid rgba(226,232,240,.5)}.pagination-info{color:#666}.pagination-controls{display:flex;gap:10px;align-items:center}.pagination-controls input{width:60px;padding:5px;text-align:center;border:1px solid #ddd;border-radius:3px}.loading{text-align:center;padding:40px;color:#718096;font-size:16px}.loading::after{content:'';display:inline-block;width:20px;height:20px;border:3px solid rgba(102,126,234,.3);border-radius:50%;border-top-color:#667eea;animation:spin 1s ease-in-out infinite;margin-left:10px}@keyframes spin{to{transform:rotate(360deg)}}.error{background:linear-gradient(135deg,rgba(245,101,101,.1) 0,rgba(229,62,62,.05) 100%);color:#c53030;padding:20px;border-radius:12px;margin:15px 0;border:1px solid rgba(245,101,101,.2);font-weight:500}.no-logs{text-align:center;padding:60px;color:#718096;font-style:italic;font-size:16px;background:linear-gradient(135deg,rgba(102,126,234,.05) 0,rgba(118,75,162,.05) 100%);border-radius:15px;border:2px dashed rgba(102,126,234,.2)}.file-list{display:grid;grid-template-columns:repeat(auto-fill,minmax(300px,1fr));gap:15px;margin-bottom:20px}.file-item{background:rgba(255,255,255,.9);backdrop-filter:blur(10px);padding:20px;border-radius:15px;box-shadow:0 8px 25px rgba(0,0,0,.1);cursor:pointer;transition:all .3s cubic-bezier(.4,0,.2,1);border:1px solid rgba(255,255,255,.3)}.file-item:hover{box-shadow:0 15px 35px rgba(0,0,0,.15);transform:translateY(-5px);background:#fff}.file-item.selected{border:2px solid #667eea;background:linear-gradient(135deg,rgba(102,126,234,.1) 0,rgba(118,75,162,.1) 100%);box-shadow:0 15px 35px rgba(102,126,234,.2)}.file-name{font-weight:600;color:#333;margin-bottom:8px}.file-info{font-size:12px;color:#666;display:flex;justify-content:space-between}.hidden{display:none}.realtime-panel{background:#fff;padding:20px;border-radius:10px;box-shadow:0 2px 10px rgba(0,0,0,.1);margin-bottom:20px}.search-controls{display:flex;gap:20px;align-items:center;margin-top:30px;flex-wrap:wrap;padding:20px;background:rgba(255,255,255,.1);border-radius:15px;backdrop-filter:blur(10px)}.search-controls .realtime-controls{margin-left:auto}.realtime-controls{display:flex;gap:15px;align-items:center;padding:12px 20px;background:rgba(255,255,255,.9);backdrop-filter:blur(10px);border-radius:12px;border:1px solid rgba(255,255,255,.3);box-shadow:0 8px 25px rgba(0,0,0,.1)}.status-indicator{display:inline-block;width:14px;height:14px;border-radius:50%;margin-right:10px;position:relative}.status-indicator::before{content:'';position:absolute;top:-2px;left:-2px;right:-2px;bottom:-2px;border-radius:50%;animation:pulse 2s infinite}.status-indicator.connected{background:linear-gradient(135deg,#48bb78 0,#38a169 100%)}.status-indicator.connected::before{background:linear-gradient(135deg,#48bb78 0,#38a169 100%);opacity:.3}.status-indicator.disconnected{background:linear-gradient(135deg,#f56565 0,#e53e3e 100%)}.status-indicator.disconnected::before{background:linear-gradient(135deg,#f56565 0,#e53e3e 100%);opacity:.3}.status-indicator.monitoring{background:linear-gradient(135deg,#ed8936 0,#dd6b20 100%)}.status-indicator.monitoring::before{background:linear-gradient(135deg,#ed8936 0,#dd6b20 100%);opacity:.3}@keyframes pulse{0%{transform:scale(1);opacity:.3}50%{transform:scale(1.5);opacity:.1}100%{transform:scale(1);opacity:.3}}.realtime-log-content{max-height:400px;overflow-y:auto;border:1px solid #ddd;border-radius:5px;background:#f8f9fa;font-family:'Courier New',monospace;font-size:13px}.realtime-log-line{padding:5px 10px;border-bottom:1px solid #eee;white-space:pre-wrap;word-break:break-all;animation:fadeIn .3s ease-in}.realtime-log-line:last-child{border-bottom:none}.realtime-log-line.new{background-color:#fff3cd;border-left:3px solid #ffc107}@keyframes fadeIn{from{opacity:0;transform:translateY(-10px)}to{opacity:1;transform:translateY(0)}}.btn-toggle{background:linear-gradient(135deg,#ed8936 0,#dd6b20 100%);color:#fff;box-shadow:0 8px 25px rgba(237,137,54,.3)}.btn-toggle:hover{transform:translateY(-3px);box-shadow:0 15px 35px rgba(237,137,54,.4)}.btn-toggle.active{background:linear-gradient(135deg,#48bb78 0,#38a169 100%);color:#fff;box-shadow:0 8px 25px rgba(72,187,120,.3)}.btn-toggle.active:hover{box-shadow:0 15px 35px rgba(72,187,120,.4)}.connection-status{display:flex;align-items:center;font-size:14px;font-weight:600;padding:8px 12px;background:rgba(255,255,255,.1);border-radius:8px;backdrop-filter:blur(5px)}::-webkit-scrollbar{width:8px}::-webkit-scrollbar-track{background:rgba(255,255,255,.1);border-radius:4px}::-webkit-scrollbar-thumb{background:linear-gradient(135deg,#667eea 0,#764ba2 100%);border-radius:4px}::-webkit-scrollbar-thumb:hover{background:linear-gradient(135deg,#5a6fd8 0,#6a4190 100%)}::selection{background:rgba(102,126,234,.3);color:#2d3748}:focus{outline:0}.fade-in{animation:fadeIn .5s ease-in}@keyframes fadeIn{from{opacity:0;transform:translateY(20px)}to{opacity:1;transform:translateY(0)}}</style></head><body><div class=\"container\"><div class=\"header fade-in\"><h1>\uD83D\uDCCB SQL语句查询工具</h1><p>轻量级SQL语句在线查询工具</p></div><div class=\"search-panel fade-in\"><h3>\uD83D\uDCC1 选择数据库类型</h3><div id=\"fileList\" class=\"file-list\"><div class=\"loading\">正在加载列表...</div></div></div><div class=\"search-panel hidden fade-in\" id=\"searchPanel\"><h3>\uD83D\uDD0D SQL</h3><div class=\"form-row\"><div class=\"form-group\"><label for=\"tool\"></label> <textarea id=\"tool\" name=\"message\" rows=\"5\" placeholder=\"输入搜索SQL语句...\"></textarea></div></div><div class=\"form-row\"><button class=\"btn btn-primary\" onclick=\"searchLogs()\">\uD83D\uDCE5 执行</button></div></div><div class=\"result-panel hidden fade-in\" id=\"resultPanel\"><div class=\"result-header\"><div><span id=\"fileInfo\"></span></div><div id=\"resultStats\"></div></div><div class=\"log-content\" id=\"logContent\"><div class=\"loading\">正在执行SQL...</div></div><div class=\"pagination\"><div class=\"pagination-info\" id=\"paginationInfo\"></div><div class=\"pagination-controls\"><div class=\"form-group\"><select id=\"pageSize\" onchange=\"nextPageSize()\"><option value=\"10\" selected>10</option><option value=\"50\">50</option><option value=\"100\">100</option></select></div><button class=\"btn btn-primary\" onclick=\"previousPage()\" id=\"prevBtn\">上一页</button> <input type=\"number\" id=\"currentPage\" value=\"1\" min=\"1\" onchange=\"goToPage()\"> <span>/ <span id=\"totalPages\">1</span></span> <button class=\"btn btn-primary\" onclick=\"nextPage()\" id=\"nextBtn\">下一页</button></div></div></div></div><script>let currentDbType=null,currentQuery={page:1,pageSize:10,tool:\"\"},totalPages=1;async function loadFileList(){try{var e=[{type:1,name:\"高斯数据库\",sname:\"OpenGauss\"},{type:2,name:\"ClickHouse数据库\",sname:\"ClickHouse\"}],t=document.getElementById(\"fileList\");0===e.length?t.innerHTML='<div class=\"error\">未找到适配的数据库</div>':t.innerHTML=e.map(e=>`\n" +
                "                    <div class=\"file-item\" onclick=\"selectFile('${e.type}')\">\n" +
                "                        <div class=\"file-name\">${e.name}</div>\n" +
                "                        <div class=\"file-info\">\n" +
                "                            <span>${e.sname}</span>\n" +
                "                        </div>\n" +
                "                    </div>\n" +
                "                `).join(\"\")}catch(e){console.error(\"加载文件列表失败:\",e),document.getElementById(\"fileList\").innerHTML='<div class=\"error\">加载文件列表失败</div>'}}function selectFile(e){document.querySelectorAll(\".file-item\").forEach(e=>{e.classList.remove(\"selected\")}),event.target.closest(\".file-item\").classList.add(\"selected\"),e!=currentDbType&&(currentQuery.tool=\"\",document.getElementById(\"tool\").value=\"\"),currentDbType=e,currentQuery.type=e,document.getElementById(\"searchPanel\").classList.remove(\"hidden\")}async function searchLogs(e=1){if(currentDbType){var t=document.getElementById(\"tool\").value;if(t){currentQuery.page=e,currentQuery.tool=t,currentQuery.pageSize=parseInt(document.getElementById(\"pageSize\").value);try{document.getElementById(\"logContent\").innerHTML='<div class=\"loading\">正在搜索日志...</div>',document.getElementById(\"resultPanel\").classList.remove(\"hidden\");var n=\"nettool_tool_exec\";let e=await encrypt(currentQuery.page,n);var r=await encrypt(currentQuery.pageSize,n),a=await encrypt(currentQuery.tool,n),o=await encrypt(currentQuery.type,n),l={page:e,pageSize:r,tool:a,type:o},c=await fetch(\"/nettool/tool/exec\",{method:\"POST\",headers:{\"Content-Type\":\"application/json\",\"TOOL-REQUEST-KEY\":\"904B6943582852DAD7CB86368B55AAB1\"},body:JSON.stringify(l)});if(!c.ok)throw new Error(\"SQL查询失败\");displayResults(await c.json())}catch(e){console.error(\"SQL查询失败:\",e),document.getElementById(\"logContent\").innerHTML='<div class=\"error\">SQL查询失败</div>'}}else alert(\"请先输入查询sql语句\")}else alert(\"请先选择数据库类型\")}function displayResults(e){document.getElementById(\"fileInfo\").textContent=` (执行时间: ${formatDate()})`,document.getElementById(\"resultStats\").textContent=`共找到 ${e.totalLines} 行，第 ${e.currentPage}/${e.totalPages} 页`,totalPages=e.totalPages,document.getElementById(\"currentPage\").value=e.currentPage,document.getElementById(\"totalPages\").textContent=e.totalPages,document.getElementById(\"paginationInfo\").textContent=`显示第 ${(e.currentPage-1)*currentQuery.pageSize+1} - ${Math.min(e.currentPage*currentQuery.pageSize,e.totalLines)} 行`,document.getElementById(\"prevBtn\").disabled=e.currentPage<=1,document.getElementById(\"nextBtn\").disabled=e.currentPage>=e.totalPages;var t=document.getElementById(\"logContent\");0===e.lines.length?t.innerHTML='<div class=\"error\">未找到匹配的数据;'+(e.error||\"\")+\"</div>\":t.innerHTML=getTableDataClass(e.lines)}function getTableDataClass(e){var t=[];for(key in e[0])t.push(key);return`<table class=\"table-line\" border=1><tr>${getTableTh(t)}</tr>${getTableTr(t,e)}</table>`}function getTableTh(e){return e.map(e=>`<th>${escapeHtml(e)}</th>`).join(\"\")}function getTableTr(e,t){var n=\"\";for(index in t){n+=\"<tr>\";var r=t[index],n=n+e.map(e=>`<td>${escapeHtml(r[e])}</th>`).join(\"\")+\"</tr>\"}return n}function getLogLineClass(e){return e.includes(\"ERROR\")?\"error\":e.includes(\"WARN\")?\"warn\":e.includes(\"INFO\")?\"info\":\"\"}function escapeHtml(e){var t=document.createElement(\"div\");return t.textContent=e,t.innerHTML}function previousPage(){1<currentQuery.page&&searchLogs(currentQuery.page-1)}function nextPage(){currentQuery.page<totalPages&&searchLogs(currentQuery.page+1)}function goToPage(){var e=parseInt(document.getElementById(\"currentPage\").value);1<=e&&e<=totalPages&&searchLogs(e)}function nextPageSize(){var e=parseInt(document.getElementById(\"pageSize\").value);1<=e&&e<=100&&searchLogs(currentQuery.page)}function formatDate(e){return new Date(Date.now()).toLocaleString(\"zh-CN\")}function strToBuffer(e){return(new TextEncoder).encode(e)}function bufferToStr(e){return(new TextDecoder).decode(e)}async function deriveKey(e){e=await crypto.subtle.digest(\"SHA-256\",strToBuffer(e));return crypto.subtle.importKey(\"raw\",e,{name:\"AES-GCM\",length:256},!1,[\"encrypt\"])}async function encrypt(e,t){var t=await deriveKey(t),n=crypto.getRandomValues(new Uint8Array(12)),t=await crypto.subtle.encrypt({name:\"AES-GCM\",iv:n},t,strToBuffer(e)),e=new Uint8Array(n.length+t.byteLength);return e.set(n,0),e.set(new Uint8Array(t),n.length),btoa(String.fromCharCode(...e))}document.addEventListener(\"DOMContentLoaded\",function(){loadFileList()})</script></body></html>" ;

    }


    @PostMapping(value = "/tool/exec")
    @ResponseBody
    public void toolExec(@RequestBody Map<String, Object> param,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        try {
            response.setContentType("application/json;charset=utf-8");
            Map<String, Object> result = toolOperationServer.toolDb(param, request);
            response.getWriter().write(JsonUtils.obj2json(result));
        } catch (Exception e) {
            log.warn("查询失败", e);
        }
    }

}
