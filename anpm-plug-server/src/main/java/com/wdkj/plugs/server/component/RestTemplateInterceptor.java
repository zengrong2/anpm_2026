package com.wdkj.plugs.server.component;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.CollectionUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/10/23
 * 描述： RestTemplate 连接请求 国际化拦截语言
 */
public class RestTemplateInterceptor implements ClientHttpRequestInterceptor {

    private static Logger log = LoggerFactory.getLogger(RestTemplateInterceptor.class);

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {

        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();

        String header = null;
        if (null == requestAttributes) {
            HttpHeaders headers = request.getHeaders();
            if (null != headers) {
                // 获取请求投中的语言标志
                List<String> acceptLanguage = headers.getOrDefault(BaseConstant.ACCEPT_LANGUAGE_LOCALE, Lists.newArrayList());
                if (!CollectionUtils.isEmpty(acceptLanguage)) {
                    header = acceptLanguage.get(0);
                }
            }
        } else {
            ServletRequestAttributes attributes = (ServletRequestAttributes) requestAttributes;
            HttpServletRequest httpRequest = attributes.getRequest();
            header = httpRequest.getHeader(BaseConstant.ACCEPT_LANGUAGE_LOCALE);
        }
        //传递语言文件
        String language = "zh";
        log.info("RestTemplate 请求语言header：{} ", header);
        if (StringUtils.isBlank(header)) {
            LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
            if (LanguageEnum.ENGLISH.equals(languageEnum)) {
                language = "en";
            }
        }
        // 是否是内部的请求，是就忽略验证
        request.getHeaders().add(Constants.INNER_REQ_KEY, Constants.INNER_REQ_VALUE);
        // 必须这样来设置，才不会报错。
        request.getHeaders().add(BaseConstant.ACCEPT_LANGUAGE_LOCALE, language);
        // 保证请求继续执行
        return execution.execute(request, body);
    }
}
