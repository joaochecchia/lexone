import {
  createContext,
  useContext,
  useEffect,
  useState,
  ReactNode,
} from "react";
import { useNavigate } from "react-router-dom";
import { api } from "@/lib/api";

type UserRole = "admin" | "dono" | "advogado" | "cliente";

interface User {
  id: number;
  email: string;
  nome: string;
  role: UserRole;
}

interface AuthContextType {
  user: User | null;
  isAuthenticated: boolean;
  loading: boolean;
  login: (email: string, password: string, redirectTo?: string) => Promise<void>;
  logout: () => Promise<void>;
  updateUser: (data: Partial<Pick<User, "nome" | "email">>) => void;
}

interface MeResponse {
  Body: {
    id: number;
    email: string;
    nome: string;
    role: UserRole;
  };
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

const redirectMap: Record<UserRole, string> = {
  admin: "/admin/escritorios",
  dono: "/dono/chats",
  advogado: "/advogado/chats",
  cliente: "/cliente/chat",
};

export const AuthProvider = ({ children }: { children: ReactNode }) => {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  // Restaura sessao via /auth/me (valida o cookie HttpOnly no backend)
  useEffect(() => {
    const restoreSession = async () => {
      try {
        const response = await api.get<MeResponse>("/auth/me");
        const { id, email, nome, role } = response.data.Body;

        setUser({ id, email, nome, role });
      } catch {
        setUser(null);
      } finally {
        setLoading(false);
      }
    };

    restoreSession();
  }, []);

  const login = async (email: string, password: string, redirectTo?: string) => {
    // Backend autentica e define o cookie HttpOnly — frontend nao ve o token
    await api.post("/auth/login", { email, senha: password });

    // Busca os dados do usuario usando o cookie recem-definido
    const meResponse = await api.get<MeResponse>("/auth/me");
    const { id, email: userEmail, nome, role } = meResponse.data.Body;

    const userData: User = { id, email: userEmail, nome, role };

    setUser(userData);

    navigate(redirectTo ?? redirectMap[role]);
  };

  const logout = async () => {
    try {
      await api.post("/auth/logout"); // backend limpa o cookie HttpOnly
    } catch {
      // ignora erros de rede no logout
    }
    setUser(null);
    navigate("/login");
  };

  const updateUser = (data: Partial<Pick<User, "nome" | "email">>) => {
    setUser((prev) => {
      if (!prev) return prev;
      return { ...prev, ...data };
    });
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: !!user,
        loading,
        login,
        logout,
        updateUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth deve ser usado dentro de AuthProvider");
  }
  return context;
};
