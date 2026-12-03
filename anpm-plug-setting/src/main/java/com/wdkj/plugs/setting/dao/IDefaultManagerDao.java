package com.wdkj.plugs.setting.dao;

import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.po.SysCodeTable;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * @作者: luosh
 * @创建时间: 2021/04/01
 * @描述: 默认值持久化映射
 * @备注: 由SQL自动映射到（Dict）数据字典表 "sys_code_table"
 */
@Mapper
public interface IDefaultManagerDao {

    /**
     * 获取定义配置字典数量
     *
     * @param code       配置编码[可选]
     * @param parentCode 配置父编码[可选]
     * @return 返回匹配字典配置数量
     */
    Integer getDefDictConfigSize(@Param("code") String code, @Param("parentCode") String parentCode);

    /**
     * 新增字典定义配置
     *
     * @param config 配置字典
     * @return 返回写入数据行数量
     */
    Integer insertDefDictConfig(CodeTable config);

    /**
     * 获取定义配置字典列表
     *
     * @param id         配置ID[可选]
     * @param code       配置编码[可选]
     * @param parentCode 配置父编码[可选]
     * @return 返回匹配字典配置列表
     */
    List<CodeTable> getDefDictConfigList(@Param("id") Integer id, @Param("code") String code, @Param("parentCode") String parentCode);

    /**
     * 更新定义配置字典列表
     *
     * @param value      字典配置值
     * @param unit       字典配置单位
     * @param code       配置编码
     * @param parentCode 配置父编码
     * @return 返回数据更新行数
     */
    Integer updateDefDictConfig(
            @Param("value") String value,
            @Param("unit") String unit,
            @Param("code") String code,
            @Param("parentCode") String parentCode
    );

    List<Map<String, Object>> getCodeTableChildInfos(String parentType);

    /**
     * 批量更新
     *
     * @param codeList
     * @return
     */
    int batchUpadateCode(@Param("list") List<SysCodeTable> codeList);

    CodeTable getDefDictConfigByKey(@Param("key") String key, @Param("parentKey") String parentKey);

    CodeTable getDefDictConfigById(@Param("id") Integer id);

    Integer updateByPrimaryKeyBySelective(@Param("record") SysCodeTable sysCodeTable);

    /**
     * 新增字典定义配置
     *
     * @param config 配置字典
     * @return 返回写入数据行数量
     */
    Integer insertDefDictConfigBySelective(SysCodeTable config);
}
