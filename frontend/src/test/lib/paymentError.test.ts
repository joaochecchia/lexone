import { describe, expect, it } from "vitest";

import { getPaymentErrorMessage, getPaymentResponseMessage } from "@/lib/paymentError";

describe("paymentError", () => {
  it("prioriza mensagem detalhada enviada pelo backend", () => {
    const message = getPaymentErrorMessage(
      {
        response: {
          data: {
            message: "Pagamento recusado por saldo ou limite insuficiente.",
            details: "insufficient funds",
          },
        },
      },
      "Erro ao processar pagamento."
    );

    expect(message).toBe("Pagamento recusado por saldo ou limite insuficiente. insufficient funds");
  });

  it("extrai erros de campos quando o backend retorna validacao", () => {
    const message = getPaymentResponseMessage(
      {
        error: "Dados cadastrais inválidos.",
        fields: {
          cpf: "CPF inválido.",
        },
      },
      "Erro ao gerar PIX"
    );

    expect(message).toBe("Dados cadastrais inválidos. CPF inválido.");
  });
});
