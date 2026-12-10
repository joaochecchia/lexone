import { api } from "@/lib/api";
import { Cliente } from "@/types/cliente";
import { ApiResponse } from "@/types/apiResponse";

const normalizeCliente = (body: any): Cliente => ({
  id: body?.clienteId ?? body?.id,
  usuarioId: body?.usuarioId,
  escritorioId: body?.escritorioId,
  nome: body?.nome,
  email: body?.email,
  telefone: body?.telefone,
  cpf: body?.cpf,
  ativo: body?.ativo,
});

export const getCliente = async (): Promise<Cliente | null> => {
  const response = await api.get<ApiResponse<any>>("/cliente/me");
  return normalizeCliente(response.data.Body);
};

export const getClienteById = async (clienteId: number): Promise<Cliente | null> => {
  const response = await api.get<ApiResponse<any>>(
    `/cliente/getCliente/${clienteId}`
  );
  return normalizeCliente(response.data.Body);
};

export const getClientesByEscritorioId = async (escritorioId: number): Promise<Cliente[]> => {
  const response = await api.get<ApiResponse<any[]>>(
    `/cliente/getByEscritorioId/${escritorioId}`
  );
  return (response.data.Body ?? []).map(normalizeCliente);
};

export const createCliente = async (data: {
  nome: string;
  email: string;
  senha: string;
  telefone: string;
  cpf: string;
  escritorioId: number;
}): Promise<Cliente> => {
  const response = await api.post<ApiResponse<any>>("/cliente", data);
  return normalizeCliente(response.data.Body);
};

export const updateCliente = async (
  id: number,
  data: Partial<{ nome: string; email: string; telefone: string; cpf: string }>
): Promise<Cliente> => {
  const response = await api.put<ApiResponse<any>>(`/cliente/${id}`, data);
  return normalizeCliente(response.data.Body);
};

export const updateMeuCliente = async (
  data: Partial<{ nome: string; email: string; telefone: string; cpf: string }>
): Promise<Cliente> => {
  const response = await api.put<ApiResponse<any>>("/cliente/me", data);
  return normalizeCliente(response.data.Body);
};

export const deleteCliente = async (id: number): Promise<void> => {
  await api.delete(`/cliente/${id}`);
};
