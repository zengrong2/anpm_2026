package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.core.model.to.Result;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：
 */
public interface IExcelDataVerifyService<T> {

    String ADD_STATE = "add";
    String UPDATE_STATE = "update";
    String ERROR_STATE = "error";

    /***
     * 对应 excel 表格的 列索引号，直接返回 SysDialConfigImportExcelEnum 枚举类
     */
    Integer getCellIndex();

    /***
     *  具体的验证操作逻辑
     * @param data excel 中的数据

     * @return com.wdkj.plugs.core.model.to.Result<java.lang.String>
     *     如果没得错就返回 true，否侧就返回 false
     */
    Result<T> verifyHandler(Object data);

    /***
     *  具体的验证操作 verifyHandler 方法执行之前
     * @param data excel 中的数据

     * @return 返回 true 就继续执行，返回 false 就不会执行了
     */
    boolean verifyBefore(Object data);

    /***
     *  转换 excel 表导入的值
     * @param data excel表中的值

     * @return java.lang.Object
     */
    Object convertValue(Object data);

    /***
     * 清空缓存数据
     */
    boolean clearCache();
}
