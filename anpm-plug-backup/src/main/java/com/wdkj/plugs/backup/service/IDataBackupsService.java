package com.wdkj.plugs.backup.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.DatabaseBackup;
/**
 * @ClassName IDataBackupsService
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/3/22 17:06
 */
public interface IDataBackupsService {
    void insert(DatabaseBackup backup);

    int updateBaseBackupsById(DatabaseBackup backup);

    void updateBaseBackups(Integer id);

    void updateByPath(String filePath);

	PageList<DatabaseBackup> list(Integer pageNo, Integer pageSize);

	DatabaseBackup getById(String id);

	void delete(String id);

    int getByPath(String filePath);
}