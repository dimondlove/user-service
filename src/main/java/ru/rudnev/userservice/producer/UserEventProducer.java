package ru.rudnev.userservice.producer;

import ru.rudnev.userservice.dto.UserEvent;

/** Отправка событий о пользователях во внешнюю систему обмена сообщениями. */
public interface UserEventProducer {

    /**
     * Асинхронно отправляет событие о действии над пользователем.
     * Результат отправки не возвращается, ошибки записываются в лог.
     *
     * @param event событие, которое нужно отправить
     */
    void sendEvent(UserEvent event);
}