package com.wdkj.plugs.wifi.handler;

import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
@Service
public class DbmWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.DBM;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                Integer dbm = o1.getDbm(), dbm2 = o2.getDbm();
                if (Objects.isNull(dbm) || Objects.isNull(dbm2)) {
                    return 0;
                }
                return dbm.compareTo(dbm2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                Integer dbm = o1.getDbm(), dbm2 = o2.getDbm();
                if (Objects.isNull(dbm) || Objects.isNull(dbm2)) {
                    return 0;
                }
                return dbm2.compareTo(dbm);
            }
        };
    }
}
