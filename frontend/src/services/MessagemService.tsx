import { api } from "@/lib/api";
import { ApiResponse } from "@/types/apiResponse";
import { Mensagem } from "@/types/mensagens";

export const getMensagem = async (
  chatId: number,
  page: number
): Promise<Mensagem[]> => {
  const response = await api.get<ApiResponse<Mensagem[]>>(
    `/mensagem/chat/${chatId}/mensagens?page=${page}`
  );

  return response.data.Body;
};

export const enviarMensagemChat = async (
  chatId: number,
  conteudo: string,
  arquivos: File[] = []
): Promise<Mensagem> => {
  const formData = new FormData();

  if (conteudo.trim()) {
    formData.append("message", conteudo.trim());
  }

  arquivos.forEach((arquivo) => {
    formData.append("files", arquivo);
  });

  const response = await api.post<ApiResponse<Mensagem>>(
    `/chat/${chatId}/mensagens`,
    formData
  );

  return response.data.Body;
};
