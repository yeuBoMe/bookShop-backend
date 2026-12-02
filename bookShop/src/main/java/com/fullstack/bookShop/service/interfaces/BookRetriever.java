package com.fullstack.bookShop.service.interfaces;

import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;

import java.util.List;

public interface BookRetriever {

    List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold);
}
