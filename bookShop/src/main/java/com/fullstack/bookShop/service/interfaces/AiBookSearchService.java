package com.fullstack.bookShop.service.interfaces;

import com.fullstack.bookShop.dto.request.AiBookSearchRequest;
import com.fullstack.bookShop.dto.response.AiBookSearchResponse;

public interface AiBookSearchService {

    AiBookSearchResponse search(AiBookSearchRequest request);
}
