import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description("Missing yard slot lookup returns 404")

    request {
        method "GET"
        url "/api/yard/slots/2147483647"
    }

    response {
        status NOT_FOUND()
        headers {
            contentType applicationJson()
        }
        body([
            status: 404,
            error: "Not Found",
            message: "Yard slot not found: 2147483647"
        ])
    }
}
