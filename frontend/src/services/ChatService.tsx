import { api } from "@/lib/api";
import { Chat } from "@/types/Chat";
import { ApiResponse } from "@/types/apiResponse";
import { ChatResponse } from "@/types/chatResponse";
import { GetAllChatsResponse } from "@/types/getAllChatsResponse";

export const getAllChatsByClienteId = async (): Promise<Chat[] | null> => {
  const response = await api.get<ApiResponse<Chat[]>>("/chat/me");
  return response.data.Body;
};

export const getAllChats = async (): Promise<ChatResponse[]> => {
  try {
    const response = await api.get<GetAllChatsResponse>("/chat/getAll");
    return response.data.body;
  } catch (error: any) {
    console.error("Erro ao buscar chats:", error);
    return [];
  }
};

export const getAllChatsByEscritorioId = async (escritorioId: number): Promise<ChatResponse[]> => {
  try {
    const response = await api.get<GetAllChatsResponse>(
      `/chat/getByEscritorioId/${escritorioId}`
    );
    return response.data.body;
  } catch (error: any) {
    console.error("Erro ao buscar chats do escritório:", error);
    return [];
  }
};

type ToggleIaChatResponse = {
  Message?: string;
  message?: string;
  Body?: Chat;
  body?: Chat;
};

export const toggleIaChat = async (chatId: number): Promise<boolean> => {
  const response = await api.patch<ToggleIaChatResponse>(
    `/chat/${chatId}/toggle-ia`
  );
  const chatAtualizado = response.data.Body ?? response.data.body;

  if (!chatAtualizado) {
    throw new Error("Resposta invalida ao alternar IA do chat");
  }

  return chatAtualizado.iaAtiva;
};
