package com.wdkj.plugs.alarm.degradation.path.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;

import com.wdkj.plugs.alarm.degradation.path.service.GenerateReportService;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;

import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/analysis")
public class GenerateReportController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(GenerateReportController.class);


    @Autowired
    private GenerateReportService generateReportService ;

    /**
     * @return
     */
    @PostMapping("/generateReport")
    public Result<?> generateReport(HttpServletRequest request, @RequestBody GenerateReportQuery generateReportQuery){
        try {
//            User user = Context.getCurrentUser(request);
//            if (user == null) {
//                return new Result<>(MessageEnum.LOGIN_NO);
//            }
//            List<Integer> orgIds = super.currentUserOrgIds(request);
            TreadPoolUtil.getInstance().getExecutor().execute(() -> {
                String language = request.getHeader("Accept-Language");
                if(language != null){
                    Locale locale ;
                    if(language.equals("en")){
                        locale = new Locale("en","US");
                    } else {
                        locale = new Locale("zh","CN");
                    }
                    LocaleContextHolder.setLocale(locale);
                    System.out.println(localeMessage.getMessage("analysis.ProgramException"));
                }
                String message = "";
                try {
                    generateReportService.updateTime(generateReportQuery,generateReportQuery.getOrgIds(),generateReportQuery.getRecordIdDoc(),generateReportQuery.getRecordIdPpt());
                    message = generateReportService.generateReport(generateReportQuery,generateReportQuery.getOrgIds(),generateReportQuery.getRecordIdDoc(),generateReportQuery.getRecordIdPpt());
                }catch (Exception e){
                    e.printStackTrace();
                }
                if(message == null){
                    message = localeMessage.getMessage("analysis.ProgramException");
                }
                if(!message.equals("")){
                    generateReportService.updateErrorStatus(generateReportQuery.getRecordIdDoc(),generateReportQuery.getRecordIdPpt(),message);
                }
//                generateReportService.deleteFiles(generateReportQuery.getRecordIdDoc(),generateReportQuery.getRecordIdPpt());

            });
            return new Result<>(MessageEnum.SUCCESS, "");
        } catch (ParamException e) {
            logger.error("generateReportError!error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
