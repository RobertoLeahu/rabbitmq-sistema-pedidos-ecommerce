# Procesamiento de pedidos con microservicios, RabbitMQ y Saga

Sistema de ejemplo de un e-commerce que reparte el ciclo de un pedido entre varios servicios. Cuando un cliente crea un pedido, el servicio de pedidos publica un evento. RabbitMQ lo entrega en paralelo a inventario, envíos y notificaciones. Si el stock no alcanza, el inventario dispara la compensación: el pedido se cancela, el envío se anula y el cliente recibe un aviso.

Cada servicio tiene su propia base de datos en memoria (H2). Ninguno llama por HTTP a los demás. La coordinación es asíncrona, por mensajes.

## Problema que resuelve

En un monolito, crear un pedido, descontar stock, preparar el envío y avisar al cliente ocurre en una sola transacción. Si el stock falla, todo se revierte junto.

Al separar esas responsabilidades aparecen dos problemas:

1. **Varios interesados necesitan el mismo hecho.** Inventario, envíos y notificaciones deben enterarse de que existe un pedido, sin que el servicio de pedidos conozca a cada uno.
2. **No hay una transacción distribuida.** El envío y el aviso pueden crearse aunque después el inventario rechace el pedido. Hay que deshacer ese trabajo ya hecho.

Este proyecto aborda el primero con un **exchange Fanout** y el segundo con una **saga por coreografía**: cada servicio reacciona a eventos y, si el pedido se rechaza, aplica su propia compensación.

## Qué hace la aplicación

1. El cliente envía un pedido a `order-api`.
2. El pedido se guarda con estado `PENDING` y se publica un `OrderEventDTO`.
3. RabbitMQ copia ese mensaje a las colas de inventario, envíos y notificaciones.
4. **Inventario** comprueba el stock. Si hay unidades, las descuenta y publica `CONFIRMED`. Si no hay, reintenta y, al agotar los intentos, registra la incidencia y publica `REJECTED`.
5. **Envíos** genera una etiqueta con número de seguimiento y estado `READY_FOR_DISPATCH`.
6. **Notificaciones** registra un mensaje de “pedido en proceso” para el correo del cliente.
7. `order-api` escucha el resultado:
   - `CONFIRMED` pasa el pedido a `CONFIRMED`.
   - `REJECTED` pasa el pedido a `CANCELLED`.
8. En el rechazo, envíos y notificaciones deben anular el envío (`CANCELLED`) y registrar un correo de disculpa con el motivo.

El correo no se envía a un servidor SMTP: queda persistido como un registro de notificación.

## Arquitectura

```mermaid
flowchart TB
    Cliente(["Cliente"])

    subgraph pedidos ["order-api · :8080 · H2 orderdb"]
        Crear["POST /api/orders<br/>persiste PENDING"]
        Estado["actualiza a<br/>CONFIRMED o CANCELLED"]
        StatusQ[("orderStatusQueue")]
        StatusQ --> Estado
    end

    Fanout{{"orderFanoutExchange<br/>Fanout"}}
    Saga{{"orderSagaDirectExchange<br/>Direct"}}

    subgraph inventario ["inventory-service · :8081 · H2 inventorydb"]
        InvQ[("inventoryQueue<br/>x-dead-letter-exchange")]
        Decision{"¿hay stock?"}
        Reserva["descuenta stock"]
        Reintentos["3 reintentos<br/>2 s · 4 s · 8 s"]
        DLX{{"failedOrdersExchange<br/>DLX Fanout"}}
        DLQ[("failedOrdersQueue<br/>DLQ")]
        Auditoria["guarda FailedOrderRecord<br/>publica REJECTED"]
        InvQ --> Decision
        Decision -->|sí| Reserva
        Decision -->|no| Reintentos
        Reintentos -->|"mensaje rechazado"| DLX
        DLX --> DLQ
        DLQ --> Auditoria
    end

    subgraph envios ["shipping-service · :8083 · H2 shippingdb"]
        ShipQ[("shippingQueue")]
        Envio["crea envío<br/>READY_FOR_DISPATCH"]
        ShipComp[("shippingCompensationQueue")]
        EnvioCancel["marca CANCELLED"]
        ShipQ --> Envio
        ShipComp --> EnvioCancel
    end

    subgraph avisos ["notification-service · :8082 · H2 notificationdb"]
        NotifQ[("notificationQueue")]
        Aviso["registra aviso<br/>pedido en proceso"]
        NotifComp[("notificationCompensationQueue")]
        Disculpa["registra correo<br/>de cancelación"]
        NotifQ --> Aviso
        NotifComp --> Disculpa
    end

    Cliente -->|"HTTP"| Crear
    Crear -->|"publica OrderEventDTO"| Fanout
    Fanout --> InvQ
    Fanout --> ShipQ
    Fanout --> NotifQ

    Reserva -->|"order.confirmed"| Saga
    Auditoria -->|"order.rejected"| Saga
    Saga -->|"order.confirmed<br/>order.rejected"| StatusQ
    Saga -.->|"order.rejected"| ShipComp
    Saga -.->|"order.rejected"| NotifComp

    classDef servicio fill:#e8f4fc,stroke:#1d6fa5,color:#0b3a5b
    classDef exchange fill:#fff4e0,stroke:#c47b12,color:#5c3b00
    classDef cola fill:#eef7ee,stroke:#2f7d4a,color:#143d24
    classDef decision fill:#fdecec,stroke:#b33a3a,color:#5c1515
    classDef cliente fill:#f3f0fb,stroke:#5b4b8a,color:#2c2348

    class Crear,Estado,Reserva,Reintentos,Auditoria,Envio,EnvioCancel,Aviso,Disculpa servicio
    class Fanout,DLX,Saga exchange
    class StatusQ,InvQ,ShipQ,NotifQ,DLQ,ShipComp,NotifComp cola
    class Decision decision
    class Cliente cliente
```

Los exchanges van en ámbar, las colas en verde y los pasos de cada servicio en azul. Las flechas discontinuas son el enlace previsto de la compensación: `order.rejected` debería llegar a envíos y notificaciones. Con el código actual esas colas quedan unidas al Fanout del pedido nuevo; el detalle está al final del documento.

Hay cuatro procesos Spring Boot independientes. No hay API Gateway ni servicio de descubrimiento. RabbitMQ es el único punto de integración.

### Servicios

| Servicio | Puerto | Base H2 | Responsabilidad |
| --- | --- | --- | --- |
| `order-api` | 8080 | `orderdb` | Recibe el pedido, lo persiste y publica el evento. Actualiza el estado cuando llega el resultado de inventario. |
| `inventory-service` | 8081 | `inventorydb` | Descuenta stock o rechaza el pedido. Publica el resultado de la saga. Guarda los pedidos fallidos. |
| `notification-service` | 8082 | `notificationdb` | Registra el aviso de pedido en proceso y, en la compensación, el aviso de cancelación. |
| `shipping-service` | 8083 | `shippingdb` | Crea la orden de envío y, en la compensación, la marca como `CANCELLED`. |

Al arrancar, inventario carga dos productos:

| Código | Stock inicial |
| --- | --- |
| `PROD-001` | 100 |
| `PROD-002` | 50 |

### Decisiones de diseño

- **Coreografía, no orquestación.** No existe un coordinador central que llame a cada paso. `order-api` publica el hecho “se creó un pedido”. Inventario decide el desenlace y publica `order.confirmed` u `order.rejected`. El resto reacciona.
- **Fanout para el hecho inicial.** Un exchange Fanout ignora la routing key y entrega una copia a cada cola enlazada. Así se añade un consumidor nuevo (por ejemplo facturación) sin cambiar a quien publica.
- **Direct para el resultado de la saga.** El desenlace sí se distingue: `order.confirmed` y `order.rejected`. `order-api` enlaza su cola a las dos claves. La compensación de envíos y notificaciones está asociada al rechazo.
- **Efectos optimistas.** Envíos y notificaciones actúan al recibir el pedido, sin esperar al stock. Eso permite el paralelismo del Fanout y obliga a compensar si inventario rechaza.
- **Base de datos por servicio.** Cada uno usa su propio H2 en memoria. No hay tablas compartidas. El contrato entre servicios son los DTO de mensaje, duplicados en cada proyecto.
- **Colas durables.** Las colas se declaran con `durable = true`. Los datos de negocio viven en H2 y se pierden al parar el proceso.

## Topología de RabbitMQ

| Exchange | Tipo | Quién publica | Qué transporta |
| --- | --- | --- | --- |
| `orderFanoutExchange` | Fanout | `order-api` | `OrderEventDTO` del pedido recién creado |
| `orderSagaDirectExchange` | Direct | `inventory-service` | `OrderResultEventDTO` con clave `order.confirmed` u `order.rejected` |
| `failedOrdersExchange` | Fanout | RabbitMQ, como Dead Letter Exchange | El `OrderEventDTO` original, tras agotar reintentos |

| Cola | Enlace | Consumidor | Acción |
| --- | --- | --- | --- |
| `inventoryQueue` | Fanout de pedidos. Argumento `x-dead-letter-exchange=failedOrdersExchange` | Inventario | Descontar stock o fallar |
| `shippingQueue` | Fanout de pedidos | Envíos | Crear envío `READY_FOR_DISPATCH` |
| `notificationQueue` | Fanout de pedidos | Notificaciones | Registrar aviso de pedido en proceso |
| `failedOrdersQueue` | Fanout de pedidos fallidos | Inventario | Auditar el fallo y publicar `REJECTED` |
| `orderStatusQueue ` | Direct, claves `order.confirmed` y `order.rejected` | `order-api` | Pasar el pedido a `CONFIRMED` o `CANCELLED` |
| `shippingCompensationQueue` | Compensación de la saga | Envíos | Pasar el envío a `CANCELLED` |
| `notificationCompensationQueue` | Compensación de la saga | Notificaciones | Registrar el correo de cancelación |

El nombre real de la cola de estado en el código incluye un espacio final: `orderStatusQueue `. Productor, binding y listener usan la misma constante, así que coinciden entre sí.

Los mensajes se serializan a JSON con `JacksonJsonMessageConverter`.

### Reintentos y DLQ

Solo inventario reintenta. Si `deductStock` lanza `InsufficientStockException` (producto inexistente o unidades insuficientes):

- el listener no reencola el mensaje (`default-requeue-rejected=false`);
- Spring AMQP reintenta hasta 3 veces;
- espera inicial de 2 segundos, con multiplicador 2 (2 s, 4 s, 8 s);
- al agotar los intentos, RabbitMQ mueve el mensaje al exchange `failedOrdersExchange` (DLX);
- la DLQ `failedOrdersQueue` lo consume, guarda un `FailedOrderRecord` y publica el rechazo de la saga.

El stock no se descuenta cuando la validación falla: la excepción se lanza antes del `save`.

### Contratos de mensaje

`OrderEventDTO` (pedido creado):

| Campo | Significado |
| --- | --- |
| `orderId` | Identificador generado por `order-api` |
| `productCode` | Código de producto, por ejemplo `PROD-001` |
| `quantity` | Unidades pedidas |
| `totalPrice` | Importe total |
| `customerEmail` | Destinatario del aviso |
| `shippingAddress` | Dirección del envío |

`OrderResultEventDTO` (resultado de inventario):

| Campo | Significado |
| --- | --- |
| `orderId` | Pedido al que responde |
| `status` | `CONFIRMED` o `REJECTED` |
| `reason` | Texto de la reserva o del fallo de stock |
| `customerEmail` | Se reenvía para el correo de cancelación |

## Flujos

### Pedido con stock

```mermaid
sequenceDiagram
    participant Cliente
    participant Order as order-api
    participant Fanout as orderFanoutExchange
    participant Inv as inventory-service
    participant Ship as shipping-service
    participant Notif as notification-service
    participant Saga as orderSagaDirectExchange

    Cliente->>Order: POST /api/orders
    Order->>Order: guarda PENDING
    Order->>Fanout: OrderEventDTO
    Fanout->>Inv: inventoryQueue
    Fanout->>Ship: shippingQueue
    Fanout->>Notif: notificationQueue
    Inv->>Inv: descuenta stock
    Ship->>Ship: READY_FOR_DISPATCH
    Notif->>Notif: aviso "en proceso"
    Inv->>Saga: order.confirmed
    Saga->>Order: orderStatusQueue
    Order->>Order: estado CONFIRMED
```

### Pedido sin stock

```mermaid
sequenceDiagram
    participant Order as order-api
    participant Fanout as orderFanoutExchange
    participant Inv as inventory-service
    participant DLX as failedOrdersExchange
    participant Saga as orderSagaDirectExchange
    participant Ship as shipping-service
    participant Notif as notification-service

    Order->>Fanout: OrderEventDTO
    Fanout->>Inv: inventoryQueue
    Fanout->>Ship: crea envío READY_FOR_DISPATCH
    Fanout->>Notif: aviso "en proceso"
    Inv-->>Inv: InsufficientStockException
    Note over Inv: 3 intentos (2s, 4s, 8s)
    Inv->>DLX: mensaje rechazado
    DLX->>Inv: failedOrdersQueue
    Inv->>Inv: guarda FailedOrderRecord
    Inv->>Saga: order.rejected
    Saga->>Order: estado CANCELLED
    Saga->>Ship: envío CANCELLED
    Saga->>Notif: correo de cancelación
```

Envíos y notificaciones ya habrán hecho su trabajo cuando inventario rechaza. La saga existe para cerrar esa ventana: el rechazo deshace el envío y deja constancia del aviso de cancelación. El stock no necesita compensación porque nunca se reservó.

## API HTTP

### Crear un pedido

`POST http://localhost:8080/api/orders`

```json
{
  "productCode": "PROD-001",
  "quantity": 2,
  "totalPrice": 49.90,
  "customerEmail": "cliente@ejemplo.com",
  "shippingAddress": "Calle Mayor 1, Madrid"
}
```

Respuesta `201 Created`. El cuerpo es el pedido guardado, con `id`, `status: "PENDING"` y `createdAt`. El estado final (`CONFIRMED` o `CANCELLED`) llega después, por mensaje.

Para forzar el rechazo, pide más unidades de las disponibles (por ejemplo `quantity: 500` de `PROD-002`) o un código que no exista.

### Consultas

| Método y ruta | Qué devuelve |
| --- | --- |
| `GET http://localhost:8080/api/orders` | Pedidos y su estado |
| `GET http://localhost:8081/api/inventory` | Stock actual |
| `GET http://localhost:8081/api/inventory/failed-orders` | Incidencias de stock tras la DLQ |
| `GET http://localhost:8082/api/notifications` | Avisos registrados |
| `GET http://localhost:8083/api/shipments` | Envíos y número de seguimiento |

`order-api` acepta peticiones de cualquier origen (`@CrossOrigin`).

### Consolas H2

Cada servicio expone `/h2-console`. JDBC URL y puerto:

| Servicio | URL JDBC | Puerto |
| --- | --- | --- |
| order-api | `jdbc:h2:mem:orderdb` | 8080 |
| inventory-service | `jdbc:h2:mem:inventorydb` | 8081 |
| notification-service | `jdbc:h2:mem:notificationdb` | 8082 |
| shipping-service | `jdbc:h2:mem:shippingdb` | 8083 |

Usuario `sa`, contraseña vacía. Como la base es en memoria, hay que usar la misma JVM del servicio; al detenerlo, los datos desaparecen.

## Cómo ejecutarlo

Requisitos: Java 17, Maven y RabbitMQ en local.

RabbitMQ escucha en `localhost:5672` con usuario y contraseña `guest`. La consola de gestión, si está el plugin, queda en `http://localhost:15672`.

Con Docker:

```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

Cada servicio es un proyecto Maven aparte. Desde su carpeta interna (`order-api/order-api`, `inventory-service/inventory-service`, y lo mismo para notificaciones y envíos):

```bash
mvn spring-boot:run
```

Conviene arrancar RabbitMQ primero y después los cuatro servicios. Inventario debe estar en marcha antes de crear pedidos si se quiere descontar stock; si no lo está, el mensaje espera en `inventoryQueue`.

Orden sugerido: RabbitMQ, inventory-service, shipping-service, notification-service, order-api.

## Estructura del repositorio

```text
rabbitmq-sistema-pedidos-ecommerce/
├── order-api/order-api/
├── inventory-service/inventory-service/
├── notification-service/notification-service/
└── shipping-service/shipping-service/
```

Dentro de cada servicio, el código de mensajería sigue el mismo esquema:

- `rabbitmq/config` o `config`: exchanges, colas, bindings y el conversor JSON.
- `rabbitmq/dto`: contratos `OrderEventDTO` y `OrderResultEventDTO`.
- `rabbitmq/messaging`: productores (`RabbitTemplate`) y consumidores (`@RabbitListener`).
- `service`: reglas de negocio.
- `model` y `repository`: persistencia JPA.

Stack: Spring Boot 4.1.1, Java 17, Spring Web, Spring Data JPA, Spring AMQP, H2, Lombok.

## Estados

| Dónde | Estados |
| --- | --- |
| Pedido (`orders.status`) | `PENDING` al crearse, luego `CONFIRMED` o `CANCELLED` |
| Envío (`shipments.status`) | `READY_FOR_DISPATCH` al crearse; `CANCELLED` si llega la compensación |
| Notificación | No tiene estado: cada aviso es una fila con el texto y `sentAt` |
| Incidencia de inventario | Fila en `failed_orders` con motivo y `failedAt` |

## Nota sobre el enlace de la compensación

El diseño de la saga publica `order.rejected` en el exchange **Direct** `orderSagaDirectExchange`. `order-api` enlaza `orderStatusQueue ` a ese exchange con las routing keys `order.confirmed` y `order.rejected`.

En envíos y notificaciones, el método que enlaza la cola de compensación declara el parámetro como `FanoutExchange`, mientras el bean de la saga es un `DirectExchange`. Spring inyecta el único bean de tipo Fanout, que es `orderFanoutExchange`. Con el código actual, `shippingCompensationQueue` y `notificationCompensationQueue` quedan unidas al Fanout del pedido nuevo, no al Direct del resultado. El rechazo que publica inventario sí llega a `order-api`. Para que la anulación del envío y el correo de disculpa se disparen solo con `order.rejected`, ese binding tiene que apuntar al `DirectExchange` de la saga (y, si se quiere filtrar, a la routing key `order.rejected`).
