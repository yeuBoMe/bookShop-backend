package com.fullstack.bookShop.service.interfaces;

import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import org.springframework.ai.vectorstore.filter.Filter;

import java.util.List;

public interface BookRetriever {

    List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold);

    default List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold, Filter.Expression filterExpression) {
        return retrieve(query, topK, similarityThreshold);
    }
}
