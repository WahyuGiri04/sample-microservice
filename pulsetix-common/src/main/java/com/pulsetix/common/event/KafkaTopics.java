package com.pulsetix.common.event;

public final class KafkaTopics {

    public static final String TICKET_RESERVED = "ticket.reserved";
    public static final String TICKET_ISSUED = "ticket.issued";
    public static final String TICKET_FAILED = "ticket.failed";
    public static final String TICKET_RESERVED_DLT = "ticket.reserved.dlt";

    private KafkaTopics() {
    }
}
