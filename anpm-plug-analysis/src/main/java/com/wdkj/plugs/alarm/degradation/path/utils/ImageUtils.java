package com.wdkj.plugs.alarm.degradation.path.utils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * @author yuyue
 */
public class ImageUtils {
//	private static final String toImgTool = "D:\\wkhtmltopdf\\bin\\wkhtmltoimage.exe";

	public static void generateImage(String srcPath, String destPath,String cutPath,boolean cut,String imageTool) {
		try {
			File file = new File(destPath);
			File parent = file.getParentFile();
			//如果pdf保存路径不存在，则创建路径
			if (!parent.exists()) {
				parent.mkdirs();
			}
			StringBuilder cmd = new StringBuilder();
			if (System.getProperty("os.name").indexOf("Windows") == -1) {
				//非windows 系统
				//toPdfTool = "/home/ubuntu/wkhtmltox/bin/wkhtmltopdf";
			}
			cmd.append(imageTool);
			cmd.append(" --enable-local-file-access --javascript-delay  10000 --encoding utf-8  --quality 50 ");
			cmd.append(srcPath);
			cmd.append("  ");
			cmd.append(destPath);

			System.out.println(cmd.toString());
			Process proc = Runtime.getRuntime().exec(cmd.toString());
			proc.waitFor();
			if(cut)
				cut(destPath,cutPath);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static void cut(String path,String destPath) {
		try {
			File inputFile = new File(path); // 输入图片路径
			BufferedImage originalImage = ImageIO.read(inputFile);
			int x = 30; // 裁剪区域左上角的 x 坐标
			int y = 100; // 裁剪区域左上角的 y 坐标
			int width = 500; // 裁剪区域的宽度
			int height = 300; // 裁剪区域的高度

			BufferedImage croppedImage = originalImage.getSubimage(x, y, width, height);

			File outputFile = new File(destPath); // 输出裁剪后的图片路径
			ImageIO.write(croppedImage, "jpg", outputFile);
			inputFile.getCanonicalFile().delete();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
