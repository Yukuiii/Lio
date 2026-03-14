package com.lio.runtime;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;

/**
 * 基于 NIO 通道的底层输出流
 */
public class LioOutputStream {

    private static final byte[] NEWLINE = "\n".getBytes(StandardCharsets.UTF_8);

    /** 标准输出通道（fd=1） */
    public static final LioOutputStream STDOUT = new LioOutputStream(FileDescriptor.out);
    /** 标准错误通道（fd=2） */
    public static final LioOutputStream STDERR = new LioOutputStream(FileDescriptor.err);

    private final WritableByteChannel channel;

    /** 基于文件描述符构造输出通道 */
    public LioOutputStream(FileDescriptor fd) {
        this.channel = Channels.newChannel(new FileOutputStream(fd));
    }

    /** 写入字符串，手动进行 UTF-8 编码后直接写入通道 */
    public void write(String text) {
        writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    /** 写入字符串并追加换行符 */
    public void writeln(String text) {
        // 将文本和换行符合并为一次写入，减少系统调用次数
        byte[] textBytes = text.getBytes(StandardCharsets.UTF_8);
        byte[] combined = new byte[textBytes.length + NEWLINE.length];
        System.arraycopy(textBytes, 0, combined, 0, textBytes.length);
        System.arraycopy(NEWLINE, 0, combined, textBytes.length, NEWLINE.length);
        writeBytes(combined);
    }

    /** 直接写入原始字节到文件描述符 */
    public void writeBytes(byte[] data) {
        try {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            // 循环写入确保所有字节都被写出（处理短写情况）
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
        } catch (IOException e) {
            throw new RuntimeException("I/O 写入失败: " + e.getMessage(), e);
        }
    }
}
