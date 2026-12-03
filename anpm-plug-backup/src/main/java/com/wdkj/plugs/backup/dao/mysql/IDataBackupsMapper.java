package com.wdkj.plugs.backup.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.DatabaseBackup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * @ClassName IDataBackupsMapper
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/3/22 17:08
 */
@Mapper
@Component
public interface IDataBackupsMapper {
    void insert(DatabaseBackup backup);

    PageList<DatabaseBackup> getBackupsList(PageBounds pageBounds);

    void updateBaseBackups(@Param("id") Integer id);

    int updateBaseBackupsById(DatabaseBackup backup);

    void updateByPath(@Param("filePath") String filePath);

	DatabaseBackup getById(@Param("id")String id);

	void delete(@Param("id")String id);

    int getByPath(String filePath);

    List<Map<String, Object>> getAllGaussView();

    List<Map<String, Object>> getAllGaussFunc();

}