import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import { MessageText } from "@/components/chat/MessageText";

describe("MessageText", () => {
  it("preserva quebras de linha manuais", () => {
    const { container } = render(<MessageText text={"Primeira linha\nSegunda linha"} />);

    expect(container.textContent).toContain("Primeira linha");
    expect(container.textContent).toContain("Segunda linha");
    expect(container.querySelectorAll("br")).toHaveLength(1);
  });

  it("renderiza listas de topicos e listas numeradas", () => {
    const { container } = render(
      <MessageText text={"Documentos:\n- RG\n- CPF\n\nPassos:\n1. Assinar\n2. Enviar"} />
    );

    expect(container.querySelectorAll("ul li")).toHaveLength(2);
    expect(container.querySelectorAll("ol li")).toHaveLength(2);
    expect(container.textContent).toContain("RG");
    expect(container.textContent).toContain("Assinar");
  });
});
