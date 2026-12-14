package com.css.purchase.config;

import com.css.purchase.handler.Correlation;
import com.css.purchase.handler.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;

/** Writes the Lab 4 error record from a security filter, where the advice is not reached. */
final class ErrorJson {

  private ErrorJson() {
  }

  static void write(HttpServletResponse response, ObjectMapper mapper,
      int status, String code, String message) throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    mapper.writeValue(
        response.getOutputStream(), new ErrorResponse(code, message, Correlation.current()));
  }
}
