import { api } from "@/lib/api";
import { Dono } from "@/types/dono";
import { ApiResponse } from "@/types/apiResponse";

const normalizeDono = (body: any): Dono => ({
  id: body?.donoId ?? body?.id,
  usuarioId: body?.usuarioId,
  escritorioId: body?.escritorioId,
  nome: body?.nome,
  email: body?.email,
  telefone: body?.telefone,
  ativo: body?.ativo,
});

export const getDono = async (): Promise<Dono | null> => {
  const response = await api.get<ApiResponse<any>>("/dono/me");
  return normalizeDono(response.data.Body);
};

export const getAllDonos = async (): Promise<Dono[]> => {
  const response = await api.get<ApiResponse<any[]>>("/dono/getAll");
  return (response.data.Body ?? []).map(normalizeDono);
};

export const createDono = async (data: {
  nome: string;
  email: string;
  senha: string;
  telefone: string;
  escritorioId: number;
}): Promise<Dono> => {
  const response = await api.post<ApiResponse<any>>("/dono", data);
  return normalizeDono(response.data.Body);
};

export const updateDono = async (
  id: number,
  data: Partial<{ nome: string; email: string; telefone: string }>
): Promise<Dono> => {
  const response = await api.put<ApiResponse<any>>(`/dono/${id}`, data);
  return normalizeDono(response.data.Body);
};

export const updateMeuDono = async (
  data: Partial<{ nome: string; email: string; telefone: string }>
): Promise<Dono> => {
  const response = await api.put<ApiResponse<any>>("/dono/me", data);
  return normalizeDono(response.data.Body);
};

export const deleteDono = async (id: number): Promise<void> => {
  await api.delete(`/dono/${id}`);
};
