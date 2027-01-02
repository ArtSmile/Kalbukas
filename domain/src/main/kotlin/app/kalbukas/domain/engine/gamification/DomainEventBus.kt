package app.kalbukas.domain.engine.gamification

import app.kalbukas.domain.model.DomainEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

/** In-process domain event bus (project-rules.md §1.3). */
@Singleton
class DomainEventBus
    @Inject
    constructor() {
        private val mutableEvents = MutableSharedFlow<DomainEvent>(extraBufferCapacity = 64)
        val events: SharedFlow<DomainEvent> = mutableEvents.asSharedFlow()
        private val handlers = CopyOnWriteArrayList<suspend (DomainEvent) -> Unit>()

        fun subscribe(handler: suspend (DomainEvent) -> Unit) {
            handlers += handler
        }

        suspend fun publish(event: DomainEvent) {
            mutableEvents.emit(event)
            for (handler in handlers) {
                handler(event)
            }
        }
    }
