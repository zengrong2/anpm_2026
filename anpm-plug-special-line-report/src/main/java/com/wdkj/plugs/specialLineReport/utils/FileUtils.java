package com.wdkj.plugs.specialLineReport.utils;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * @author yuyue
 */
public class FileUtils {
	public static void replaceFileStr(String templatePath,String targetPath, Map<String,Object> replaceMap) {
		try {
			File fileReader = new File(templatePath);
			File fileWriter = new File(targetPath);
			replaceFileStr(fileReader,fileWriter,replaceMap);
		} catch (Exception e){

		}
	}

	public static void replaceFileStr(File templatePath,File targetPath, Map<String,Object> replaceMap) {
		try{
			FileReader fileReader = new FileReader(templatePath);
			// 创建缓冲字符数组
			char[] data = new char[1024];
			StringBuilder sb = new StringBuilder();
			// fis.read(data)：将字符读入数组。在某个输入可用、发生I/O错误或者已到达流的末尾前，此方法一直阻塞。
			// 读取的字符数，如果已到达流的末尾，则返回 -1
			int rn = 0;
			while ((rn = fileReader.read(data)) > 0) { // 读取文件内容到字符串构建器
				String str = String.valueOf(data, 0, rn);// 把数组转换成字符串
				sb.append(str);
			}
			String str = sb.toString();
			for (String key : replaceMap.keySet()) {
				String value = replaceMap.get(key).toString();
				str = str.replace(key, value);
			}
			// 生成字符串，并替换搜索文本
			// 创建文件输出流
			FileWriter fileWriter = new FileWriter(targetPath);
			// 把替换完成的字符串写入文件内
			fileWriter.write(str.toCharArray());
			// 关闭文件流，释放资源
			fileReader.close();
			fileWriter.close();
//			fileWriter.flush();
			//若非目录(即文件)，则打印，提示替换完成
		} catch (Exception e){
			e.printStackTrace();
		}
	}

	public static void createDir(String path) {
		File file = new File(path);
		if(!file.exists()){
			boolean br = file.mkdirs();
		}
	}

	public static void copyFolder(String srcPath ,String destPath) throws IOException {
		File srcFile = new File(srcPath);
		File destFile = new File(destPath);
		copyFolder(srcFile,destFile);
	}

	private static void copyFolder(File sourceFolder, File destinationFolder) throws IOException {
		// 创建目标文件夹
		if (!destinationFolder.exists()) {
			destinationFolder.mkdirs();
		}

		// 复制文件和子文件夹
		File[] files = sourceFolder.listFiles();
		if (files != null) {
			for (File file : files) {
				File newFile = new File(destinationFolder.getAbsolutePath() + File.separator + file.getName());
				if (file.isDirectory()) {
					copyFolder(file, newFile);
				} else {
					Files.copy(file.toPath(), newFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	public static void copyFile(String srcPath,String destPath) throws IOException {
//		File sourceFolder, File destinationFolder
		File sourceFolder = new File(srcPath);
		File destinationFolder = new File(destPath);
		// 创建目标文件夹
		if (!destinationFolder.exists()) {
			destinationFolder.mkdirs();
		}

		// 复制文件和子文件夹
		File[] files = sourceFolder.listFiles();
		if (files != null) {
			for (File file : files) {
				File newFile = new File(destinationFolder.getAbsolutePath() + File.separator + file.getName());
				if (!file.isDirectory()) {
					Files.copy(file.toPath(), newFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	public static void copyAndReplaceFolder(File srcFile, File destFile,Map<String,Object> replaceMap ) {
		// 创建目标文件夹
		if (!destFile.exists()) {
			destFile.mkdirs();
		}
		try {
			// 复制文件和子文件夹
			File[] files = srcFile.listFiles();
			if (files != null) {
				for (File file : files) {
					File newFile = new File(destFile.getAbsolutePath() + File.separator + file.getName());
					if (file.isDirectory()) {
						copyAndReplaceFolder(file, newFile,replaceMap);
					} else {
						Files.copy(file.toPath(), newFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
						if(!file.getName().contains("png") && !file.getName().contains("jpg"))
							replaceFileStr(file,newFile,replaceMap);
					}
				}
			}
		} catch (Exception e){

		}
	}

	/**
	 * 递归删除目录及其内容
	 * @param directory 要删除的目录
	 * @return 是否删除成功
	 */
	public static boolean deleteDirectory(File directory) {
		if (directory.exists()) {
			File[] files = directory.listFiles();
			if (files != null) {
				for (File file : files) {
					if (file.isDirectory()) {
						// 递归删除子目录
						deleteDirectory(file);
					} else {
						// 删除文件
						if (!file.delete()) {
						}
					}
				}
			}
			// 删除空目录
			return directory.delete();
		}
		return false;
	}
}
