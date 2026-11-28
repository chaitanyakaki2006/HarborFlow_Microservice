import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description("Container service can allocate the first available yard slot")

    request {
        method "POST"
        url "/api/yard/allocate"
        headers {
            contentType applicationJson()
        }
        body([
            containerId: "CONTRACT-123"
        ])
    }

    response {
        status OK()
        headers {
            contentType applicationJson()
        }
        body([
            slotCode: "CONTRACT-SLOT",
            block: "C",
            status: "OCCUPIED",
            containerId: "CONTRACT-123"
        ])
    }
}
