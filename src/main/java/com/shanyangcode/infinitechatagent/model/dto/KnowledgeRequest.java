package com.shanyangcode.infinitechatagent.model.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class KnowledgeRequest implements Serializable {


    /**
     * 问题，例如：这个软件叫什么名字？
     */
    private String question;

    /**
     * 答案，例如：本项目名为「知枢 · 企业知识问答 Agent」...
     */
    private String answer;

    /**
     * 来源文件名；当前 HTTP 写入实现要求提供有效值，用于 file_name 元数据
     */
    private String sourceName;

}

