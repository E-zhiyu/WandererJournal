package com.wanderer.journal.helpers.file;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.wanderer.journal.auxiliary.enums.DirectoryPaths;
import com.wanderer.journal.auxiliary.enums.unique.LogTags;

import java.io.File;

import io.reactivex.rxjava3.core.Completable;

public class FileHelper {
    /**
     * 分享单个图片
     *
     * @param context    上下文
     * @param targetFile 需要分享的图片
     * @param intentType 指明文件类型的字符串
     */
    public static Completable shareFileCompletable(Context context, File targetFile, String intentType) {
        return Completable.defer(() -> {
            if (targetFile == null || !targetFile.exists()) {
                Log.e(LogTags.FILE_HELPER.n(), "分享的文件不存在");
                return Completable.error(new RuntimeException("分享的文件不存在"));
            }

            //获取 content 类型的 Uri
            Uri contentUri = FileProvider.getUriForFile(
                    context,
                    context.getPackageName() + ".fileprovider",
                    targetFile
            );

            //创建分享 Intent
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType(intentType);
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.putExtra(Intent.EXTRA_TEXT, targetFile.getName());

            //授予临时权限
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooserIntent = Intent.createChooser(shareIntent, targetFile.getName());
            if (chooserIntent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(chooserIntent);
                return Completable.complete();
            } else {
                return Completable.error(new RuntimeException("未找到可分享的应用"));
            }
        });
    }

    /**
     * 清空临时媒体目录
     *
     * @param context 上下文
     */
    public static void clearMediaTempDir(Context context) {
        File mediaTempDir = DirectoryPaths.MEDIA_TEMP.getDir(context);
        clearDir(mediaTempDir);
    }

    /**
     * 清理某个目录
     *
     * @param dir 需要被清理的目录
     */
    public static void clearDir(@Nullable File dir) {
        //判断目录是否可用
        Log.i(LogTags.DATA_IO_HELPER.n(), "开始清除文件……");
        if (dir == null || !dir.isDirectory() || !dir.exists()) {
            Log.e(LogTags.DATA_IO_HELPER.n(), "非目录对象或目录不存在");
            return;
        }

        //获取文件列表
        File[] files = dir.listFiles();
        if (files == null) {
            Log.e(LogTags.DATA_IO_HELPER.n(), "无法获取文件列表");
            return;
        }

        //遍历删除列表中的文件
        for (File file : files) {
            if (!file.delete()) {
                Log.w(LogTags.DATA_IO_HELPER.n(), "无法删除文件：" + file.getName());
            }
        }

        Log.i(LogTags.DATA_IO_HELPER.n(), "文件清理完毕");
    }
}