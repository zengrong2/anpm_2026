package com.wdkj.plugs.wifi.handler;

import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortModeEnum;
import com.wdkj.plugs.wifi.dto.WifiAnalysisSortDTO;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
public abstract class AbstractWifiAnalysisSortHandler implements WifiAnalysisSortHandler {



    /***
     *   字符串排序
     * @author zxq(956607644@qq.com)
     * @date 2022/9/5 18:59
     * @param str1
     * @param str2
     * @return int
     */
    public int compareToStr(String str1, String str2) {
        if (StringUtils.isBlank(str1) && StringUtils.isBlank(str2)) {
            return 0;
        }
        if(StringUtils.isBlank(str1)){
            str1 = String.valueOf(Character.MIN_VALUE);
        }
        if(StringUtils.isBlank(str2)){
            str2 = String.valueOf(Character.MIN_VALUE);
        }
        char[] chars = str1.toLowerCase().toCharArray();
        char[] chars2 = str2.toLowerCase().toCharArray();
        int size1 = chars.length, size2 = chars2.length;
        int max = Math.max(size1, size2);
        char[] compareChar = new char[]{Character.MIN_VALUE, Character.MIN_VALUE};
        for (int index = 0; index < max; index++) {
            // 元素
            if (index + 1 <= size1) {
                compareChar[0] = chars[index];
            }else{
                return  1;
            }
            if (index + 1 <= size2) {
                compareChar[1] = chars2[index];
            }else{
                return  1;
            }

            int r = Character.compare(compareChar[0], compareChar[1]);
            if (r != 0) {
                return r > 0 ? 1 : -1;
            }
            compareChar[0] = Character.MIN_VALUE;
            compareChar[1] = Character.MIN_VALUE;
        }
        return 0;
    }

    @Override
    public void doHandler(WifiAnalysisSortDTO dto) {
        List<WifiAnalysisVO> datas = dto.getDatas();
        if (CollectionUtils.isEmpty(datas)) {
            return;
        }
        Integer sort = dto.getSort();
        WifiAnalysisSortModeEnum sortMode = WifiAnalysisSortModeEnum.ASC;
        if (Objects.nonNull(sort)) {
            sortMode = WifiAnalysisSortModeEnum.of(sort);
        }
        if (WifiAnalysisSortModeEnum.ASC.equals(sortMode)) {
            Collections.sort(dto.getDatas(), ascComparator());
        } else {
            Collections.sort(dto.getDatas(), descComparator());
        }
    }
}
