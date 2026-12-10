import { Chat } from "./Chat";

export interface ChatResponse {
  chat: Chat;
  clienteId: number;
  clienteUsuarioId?: number;
  clienteNome: string;
  status?: "open" | "closed";
  ultimaMensagem: string | null;
  dataUltimaMensagem?: string | null;
  iaAtiva: boolean;
}
