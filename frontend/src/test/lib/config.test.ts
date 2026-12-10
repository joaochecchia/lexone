import { describe, it, expect, beforeEach, afterEach, vi } from "vitest";
import { getApiBaseURL } from "@/lib/config";

describe("getApiBaseURL", () => {
  const originalEnv = { ...import.meta.env };

  afterEach(() => {
    vi.unstubAllEnvs();
  });

  it("deve retornar VITE_API_URL quando definida, sem barra final", () => {
    vi.stubEnv("VITE_API_URL", "https://api.meusite.com/api/");
    const url = getApiBaseURL();
    expect(url).toBe("https://api.meusite.com/api");
  });

  it("deve retornar VITE_API_URL sem remover barra interna", () => {
    vi.stubEnv("VITE_API_URL", "https://api.meusite.com/api");
    const url = getApiBaseURL();
    expect(url).toBe("https://api.meusite.com/api");
  });

  it("deve remover apenas barra final duplicada", () => {
    vi.stubEnv("VITE_API_URL", "https://api.exemplo.com//");
    const url = getApiBaseURL();
    expect(url).toBe("https://api.exemplo.com/");
  });

  it("deve usar localhost quando VITE_API_URL ausente em modo dev", () => {
    vi.stubEnv("VITE_API_URL", "");
    vi.stubEnv("DEV", true as unknown as string);
    const url = getApiBaseURL();
    expect(url).toBe("http://localhost:8080/api");
  });

  it("deve retornar string nao vazia em qualquer cenario", () => {
    const url = getApiBaseURL();
    expect(url).toBeTruthy();
    expect(typeof url).toBe("string");
    expect(url.length).toBeGreaterThan(0);
  });

  it("URL retornada nao deve terminar com barra quando VITE_API_URL tem barra", () => {
    vi.stubEnv("VITE_API_URL", "https://producao.com/api/");
    const url = getApiBaseURL();
    expect(url.endsWith("/")).toBe(false);
  });
});
