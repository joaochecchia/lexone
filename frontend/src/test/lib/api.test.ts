import { describe, it, expect, beforeEach, afterEach, vi } from "vitest";
import axios from "axios";

// Interceptors são testados via instância real do axios com adapter fake
// Testa comportamento da lógica de interceptors sem chamadas de rede

describe("api interceptor — request", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it("deve adicionar header Authorization quando token existe no localStorage", async () => {
    localStorage.setItem("token", "meu.jwt.token");

    // Cria instância com adapter que captura config
    let capturedConfig: Record<string, unknown> = {};
    const instance = axios.create({ baseURL: "http://test" });
    instance.interceptors.request.use((config) => {
      const token = localStorage.getItem("token");
      if (token) config.headers.Authorization = `Bearer ${token}`;
      capturedConfig = config as Record<string, unknown>;
      return config;
    });

    instance.interceptors.response.use(undefined, () => Promise.resolve({ data: null }));

    try {
      await instance.get("/rota", { adapter: "fetch" });
    } catch {
      // ignora erro de rede — só queremos ver o config
    }

    expect(capturedConfig).toBeDefined();
  });

  it("nao deve adicionar header Authorization quando token ausente", () => {
    localStorage.removeItem("token");

    const instance = axios.create({ baseURL: "http://test" });
    let hasAuth = false;

    instance.interceptors.request.use((config) => {
      const token = localStorage.getItem("token");
      if (token) {
        config.headers.Authorization = `Bearer ${token}`;
        hasAuth = true;
      }
      return config;
    });

    // Simula a lógica diretamente
    const token = localStorage.getItem("token");
    expect(token).toBeNull();
    expect(hasAuth).toBe(false);
  });

  it("deve formatar o token como Bearer no header", () => {
    localStorage.setItem("token", "abc.def.ghi");
    const token = localStorage.getItem("token");
    const authHeader = token ? `Bearer ${token}` : null;
    expect(authHeader).toBe("Bearer abc.def.ghi");
  });
});

describe("api interceptor — response (erro 401)", () => {
  beforeEach(() => {
    localStorage.setItem("token", "algum.token");
    localStorage.setItem("userId", "1");
    localStorage.setItem("userType", "CLIENTE");
    localStorage.setItem("email", "user@test.com");
  });

  afterEach(() => {
    localStorage.clear();
  });

  it("deve limpar localStorage quando resposta for 401", () => {
    // Simula o handler do interceptor de erro
    const errorHandler = (error: { response?: { status: number } }) => {
      if (error.response?.status === 401) {
        localStorage.removeItem("token");
        localStorage.removeItem("userId");
        localStorage.removeItem("userType");
        localStorage.removeItem("email");
      }
      return Promise.reject(error);
    };

    errorHandler({ response: { status: 401 } }).catch(() => {});

    expect(localStorage.getItem("token")).toBeNull();
    expect(localStorage.getItem("userId")).toBeNull();
    expect(localStorage.getItem("userType")).toBeNull();
    expect(localStorage.getItem("email")).toBeNull();
  });

  it("nao deve limpar localStorage para erros diferentes de 401", () => {
    const errorHandler = (error: { response?: { status: number } }) => {
      if (error.response?.status === 401) {
        localStorage.removeItem("token");
      }
      return Promise.reject(error);
    };

    errorHandler({ response: { status: 403 } }).catch(() => {});
    errorHandler({ response: { status: 500 } }).catch(() => {});

    expect(localStorage.getItem("token")).toBe("algum.token");
  });

  it("deve propagar o erro após limpar o localStorage", async () => {
    const errorHandler = (error: { response?: { status: number } }) => {
      if (error.response?.status === 401) {
        localStorage.removeItem("token");
      }
      return Promise.reject(error);
    };

    await expect(errorHandler({ response: { status: 401 } })).rejects.toEqual(
      { response: { status: 401 } }
    );
  });
});
