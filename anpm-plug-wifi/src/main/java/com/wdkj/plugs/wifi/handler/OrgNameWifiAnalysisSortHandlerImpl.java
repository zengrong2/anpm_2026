package com.wdkj.plugs.wifi.handler;

import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Comparator;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
@Service
public class OrgNameWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.ORG_NAME;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                String orgName = o1.getOrgName(), orgName2 = o2.getOrgName();
                if (StringUtils.isBlank(orgName) || StringUtils.isBlank(orgName2)) {
                    return 0;
                }
                return orgName.compareTo(orgName2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                String orgName = o1.getOrgName(), orgName2 = o2.getOrgName();
                if (StringUtils.isBlank(orgName) || StringUtils.isBlank(orgName2)) {
                    return 0;
                }
                return orgName2.compareTo(orgName);
            }
        };
    }
}
