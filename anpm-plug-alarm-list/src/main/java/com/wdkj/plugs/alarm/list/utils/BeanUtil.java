package com.wdkj.plugs.alarm.list.utils;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

/**
 * @ClassName BeanUtil
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/8/3 16:18
 */
@Component
public class BeanUtil implements ApplicationContextAware {
    //将管理上下文的applicationContext设置成静态变量，供全局调用
    public static ApplicationContext  applicationContext;
    //定义一个获取已经实例化bean的方法
    public static <T> T getBean(Class<T> c){
        return getApplicationContext().getBean(c);
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        if (BeanUtil.applicationContext == null) {
            BeanUtil.applicationContext = applicationContext;
        }
    }

    public static ApplicationContext getApplicationContext() {
        return applicationContext;
    }
}
