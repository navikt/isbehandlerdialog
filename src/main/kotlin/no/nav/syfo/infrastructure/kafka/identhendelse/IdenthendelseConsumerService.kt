package no.nav.syfo.infrastructure.kafka.identhendelse

import no.nav.syfo.infrastructure.kafka.config.KafkaConsumerService
import no.nav.syfo.application.IdenthendelseService
import org.apache.avro.generic.GenericRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.time.Duration

class IdenthendelseConsumerService(
    private val identhendelseService: IdenthendelseService,
) : KafkaConsumerService<GenericRecord> {
    override val pollDurationInMillis: Long = 1000

    override suspend fun pollAndProcessRecords(consumer: KafkaConsumer<String, GenericRecord>) {
        val records = consumer.poll(Duration.ofMillis(pollDurationInMillis))
        if (records.count() > 0) {
            records.forEach { record ->
                if (record.value() != null) {
                    identhendelseService.handleIdenthendelse(record.value().toKafkaIdenthendelseDTO())
                } else {
                    log.warn("Identhendelse: Value of ConsumerRecord from topic $PDL_AKTOR_TOPIC is null, probably due to a tombstone. Contact the owner of the topic if an error is suspected")
                }
            }
            consumer.commitSync()
        }
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger("no.nav.syfo.identhendelse.kafka")
    }
}

fun GenericRecord.toKafkaIdenthendelseDTO(): KafkaIdenthendelseDTO {
    val records = get("identifikatorer") as? List<*>
        ?: throw IllegalStateException("Har mottatt identhendelse uten identifikatorer")
    val identifikatorer = records.map {
        val record = it as? GenericRecord
            ?: throw IllegalStateException("Har mottatt ugyldig identifikator")
        Identifikator(
            idnummer = record.get("idnummer").toString(),
            gjeldende = record.get("gjeldende").toString().toBoolean(),
            type = when (record.get("type").toString()) {
                "FOLKEREGISTERIDENT" -> IdentType.FOLKEREGISTERIDENT
                "AKTORID" -> IdentType.AKTORID
                "NPID" -> IdentType.NPID
                else -> throw IllegalStateException("Har mottatt ident med ukjent type")
            }
        )
    }
    return KafkaIdenthendelseDTO(identifikatorer)
}
