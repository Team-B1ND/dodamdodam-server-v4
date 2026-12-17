package com.b1nd.dodamdodam.nightstudy.domain.room.exception

import com.b1nd.dodamdodam.core.common.exception.ExceptionCode
import org.springframework.http.HttpStatus

enum class ProjectRoomExceptionCode(
    override val status: HttpStatus,
    override val message: String
) : ExceptionCode {
    PROJECT_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "방을 찾을 수 없어요."),
    PROJECT_ROOM_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 존재하는 방 이름이에요."),
    PERSONAL_ROOM_CLASS_REQUIRED(HttpStatus.BAD_REQUEST, "개인 심자실은 학년과 반을 입력해야 해요."),
    INVALID_PERSONAL_ROOM_CLASS(HttpStatus.BAD_REQUEST, "개인 심자실의 학년 또는 반이 올바르지 않아요."),
    INVALID_PERSONAL_ROOM_FLOOR(HttpStatus.BAD_REQUEST, "개인 심자실은 2층 또는 3층이어야 해요."),
    PERSONAL_ROOM_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 해당 학년과 반의 개인 심자실이 있어요."),
}
