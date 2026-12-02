package com.tmp.fileadmin.core.shizuku;

import com.tmp.fileadmin.core.shizuku.TmpFileEntry;
import android.os.ParcelFileDescriptor;

interface ITmpFileService {

    List<TmpFileEntry> listFiles(String path);

    boolean exists(String path);

    boolean mkdir(String path);

    boolean rename(String oldPath, String newPath);

    boolean delete(String path);

    boolean copySameSource(String srcPath, String dstPath);

    boolean moveSameSource(String srcPath, String dstPath);

    long getFileSize(String path);

    ParcelFileDescriptor openRead(String path);

    ParcelFileDescriptor openWrite(String path, boolean append);

    void destroy();
}