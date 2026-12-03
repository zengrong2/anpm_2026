package com.wdkj.plugs.wifi.adapter;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.handler.WifiAnalysisSortHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
@Component
public class WifiAnalysisAdapter {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(WifiAnalysisAdapter.class);

    private final Map<WifiAnalysisSortFieldEnum, WifiAnalysisSortHandler> sortHandler = new HashMap<>(15);

    public WifiAnalysisAdapter(List<WifiAnalysisSortHandler> analysisSortHandlers) {

        if (CollectionUtils.isEmpty(analysisSortHandlers)) {
            logger.info("wifi sort is empty ... ");
            return;
        }
        for (WifiAnalysisSortHandler handler : analysisSortHandlers) {
            sortHandler.put(handler.getCode(), handler);
        }
        logger.info("init wifi sort handler ; sort size ： {} ", sortHandler.size());
    }

    public WifiAnalysisSortHandler getSortHandler(WifiAnalysisSortFieldEnum code) {
        WifiAnalysisSortHandler handler = sortHandler.get(code);
        if (Objects.isNull(handler)) {
            throw new RuntimeException(localeMessage.getMessage("wifi.SorterDoesNot"));
        }
        return handler;
    }
}
